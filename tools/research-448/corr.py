"""Spike #481: a correction model trained on the speech engine's real mistakes (docs/spikes/481-correction-model/plan.md).

Each segment's shown text becomes scoring tokens. Candidate edits come from the engine's alternative guesses and from
#466's grammar rules; each gets features and a label (does applying it alone reduce errors against the reference).

Usage: corr.py features   build and cache candidates, features and labels for every set
       corr.py ceiling    oracle error rates on development data
       corr.py dev        train on the training sets, tune on development, write work/481/dev.json
       corr.py final      score held-out sets once with the settings frozen in work/481/frozen.json
"""
import collections
import difflib
import json
import math
import pickle
import sys
import os
import zipfile

import jiwer
import numpy as np

import grammar
import kn
from common import FILLERS, WORK, cluster_bootstrap, conversation, results_path
from dataset import load
from ewt import sentences as ewt
from grammar_score import ref_tokens, tokens
from tagger import tag
from veto import validation_rows

sys.path.insert(0, str(WORK.parents[1] / "stt-spike"))
import phrases  # noqa: E402

OUT = WORK / "481"
TAG = os.environ.get("CORR_TAG", "")
PRUNE = int(os.environ.get("CORR_PRUNE", "0"))
MAX_SPAN = 3
GRAMMAR_RULES = ("G2", "G3", "G6")
TAGS = ("NOUN", "VERB", "AUX", "PRON", "DET", "ADP", "ADJ", "ADV", "CCONJ", "SCONJ", "PART", "PROPN", "NUM", "INTJ",
        "X", "OTHER", "NONE")


def ami_rows():
    meta = {m["clip"]: m for m in map(json.loads, open(OUT / "corpus-ami/meta.jsonl"))}
    rows = []
    for line in open(results_path("481/ami-results.jsonl")):
        r = json.loads(line)
        m = meta[r["clip"]]
        rows.append({"clip": r["clip"], "set": "ami", "cluster": m["meeting"], "ref": m["ref"], "messages": r["messages"]})
    return rows


def training_meetings():
    return {json.loads(line)["meeting"] for line in open(OUT / "corpus-ami/meta.jsonl")}


def ami_lm():
    """The AMI trigram without the meetings used for training, so no feature has seen a training reference."""
    skip = training_meetings()
    with zipfile.ZipFile(kn.AMI) as z:
        keep = [n for n in z.namelist() if n.startswith("words/") and n.split("/")[1].split(".")[0] not in skip]
    orig = zipfile.ZipFile.namelist
    zipfile.ZipFile.namelist = lambda self: [n for n in orig(self) if not n.startswith("words/") or n in keep]
    try:
        lm = kn.KneserNey(list(kn.sentences()))
    finally:
        zipfile.ZipFile.namelist = orig
    if PRUNE:
        lm.c3 = collections.Counter({k: v for k, v in lm.c3.items() if v > PRUNE})
        lm.c2 = collections.Counter(k[1:] for k in lm.c3)
        lm.c1 = collections.Counter(k[1:] for k in lm.c2)
        lm.vocab = {k[0] for k in lm.c1}
        lm.d = {n: lm._discounts(c) for n, c in ((3, lm.c3), (2, lm.c2), (1, lm.c1))}
        lm.hist = {n: lm._histories(c) for n, c in ((3, lm.c3), (2, lm.c2), (1, lm.c1))}
        lm.cache = {}
    return lm


def lexicon():
    """Each word's tags in UD EWT train, engine form (lowercase), for words an edit brings in."""
    lex = collections.defaultdict(collections.Counter)
    for s in ewt("train"):
        for w, t in s:
            lex[w.lower()][t.split("+")[0]] += 1
    return {w: c.most_common(1)[0][0] for w, c in lex.items()}


def errors(ref, hyp):
    if not ref:
        return len(hyp)
    if not hyp:
        return len(ref)
    o = jiwer.process_words(" ".join(ref), " ".join(hyp))
    return o.substitutions + o.deletions + o.insertions


def apply(toks, edits):
    """edits: (start, end, replacement tokens), non-overlapping. Applied right to left."""
    out = list(toks)
    for s, e, rep in sorted(edits, key=lambda x: (-x[0], -x[1])):
        out[s:e] = list(rep)
    return out


def overlaps(a, b):
    (s1, e1), (s2, e2) = a[:2], b[:2]
    if s1 == e1 and s2 == e2:
        return s1 == s2
    if s1 == e1:
        return s2 <= s1 <= e2
    if s2 == e2:
        return s1 <= s2 <= e1
    return s1 < e2 and s2 < e1


def message_candidates(text, hyps, marks, rule_marks):
    """Candidate edits for one message, in this message's token positions, with per-candidate source facts."""
    toks = tokens(text)
    words = [t for t, _, _ in toks]
    shown_score = max((h["score"] for h in hyps if [t for t, _, _ in tokens(h["text"])] == words), default=None)
    if shown_score is None:
        shown_score = max((h["score"] for h in hyps), default=0.0)
    cands = {}
    touched = [0] * (len(words) + 1)
    for rank, h in enumerate(sorted(hyps, key=lambda h: -h["score"])):
        hw = [t for t, _, _ in tokens(h["text"])]
        for op, i1, i2, j1, j2 in difflib.SequenceMatcher(a=words, b=hw, autojunk=False).get_opcodes():
            if op == "equal":
                continue
            for k in range(i1, max(i2, i1 + 1)):
                touched[k] += 1
            if i2 - i1 > MAX_SPAN or j2 - j1 > MAX_SPAN:
                continue
            key = (i1, i2, tuple(hw[j1:j2]))
            c = cands.setdefault(key, {"hyps": 0, "best": -1e9, "rank": 9, "rules": set()})
            c["hyps"] += 1
            c["best"] = max(c["best"], h["score"])
            c["rank"] = min(c["rank"], rank)
    for rule, ms in rule_marks.items():
        for s, e, fix, _ in ms:
            if not fix:
                continue
            idx = [k for k, (_, ts, te) in enumerate(toks) if ts >= s and te <= e]
            if not idx or idx[-1] - idx[0] + 1 > MAX_SPAN:
                continue
            key = (idx[0], idx[-1] + 1, tuple(t for t, _, _ in tokens(fix)))
            c = cands.setdefault(key, {"hyps": 0, "best": -1e9, "rank": 9, "rules": set()})
            c["rules"].add(rule)
    level = [0] * len(toks)
    for lv, name in ((1, "Medium"), (2, "Tight"), (3, "UnknownWords")):
        for m in marks.get(name, []):
            for k, (_, ts, te) in enumerate(toks):
                if ts < m["end"] and m["start"] < te:
                    level[k] = max(level[k], lv)
    scores = [h["score"] for h in hyps] or [0.0]
    ctx = {"touched": touched, "top_gap": max(scores) - shown_score, "spread": max(scores) - min(scores),
           "shown_is_top": int(shown_score >= max(scores))}
    return toks, words, shown_score, cands, level, ctx


class Featurer:
    def __init__(self):
        self.ami = ami_lm()
        self.libri = phrases.Ngrams()
        self.prons = phrases.load_prons()
        self.lex = lexicon()
        self.freq = collections.Counter({k[0]: v for k, v in self.ami.c1.items()})

    def lm(self, model, seq, lo, hi):
        """Sum of log10 p over positions lo..hi-1 of seq (with sentence boundaries)."""
        padded = ["<s>", "<s>"] + seq + ["</s>"]
        return sum(model.logp(padded[i + 2], padded[i:i + 2]) for i in range(lo, min(hi, len(seq) + 1)))

    def pron(self, ws):
        out = []
        for w in ws:
            p = self.prons.get(w.replace("'", "")) or self.prons.get(w)
            if not p:
                return None
            out += list(p[0])
        return out

    def features(self, words, tags, level, shown_score, nhyps, key, c):
        i1, i2, rep = key
        rep = list(rep)
        old = words[i1:i2]
        new = words[:i1] + rep + words[i2:]
        lo, hi = max(i1 - 2, 0), i1 + len(rep) + 3
        lo_old, hi_old = max(i1 - 2, 0), i2 + 3
        f = {
            "hyps": c["hyps"], "hyp_share": c["hyps"] / max(nhyps, 1), "rank": c["rank"],
            "score_gap": (c["best"] - shown_score) if c["hyps"] else -50.0, "from_hyps": int(c["hyps"] > 0),
            **{f"rule_{r}": int(r in c["rules"]) for r in GRAMMAR_RULES},
            "n_old": len(old), "n_new": len(rep), "sub": int(bool(old) and bool(rep)),
            "ins": int(not old), "dele": int(not rep),
            "mark_max": max(level[i1:i2], default=0),
            "mark_near": max(level[max(i1 - 1, 0):i2 + 1], default=0),
            "filler_old": sum(w in FILLERS for w in old), "filler_new": sum(w in FILLERS for w in rep),
            "repeat_old": int(bool(old) and (words[i1 - 1:i1] == old[:1] or words[i2:i2 + 1] == old[-1:])),
            "repeat_new": int(bool(rep) and (words[i1 - 1:i1] == rep[:1] or words[i2:i2 + 1] == rep[-1:])),
            "ami_old": self.lm(self.ami, words, lo_old, hi_old), "ami_new": self.lm(self.ami, new, lo, hi),
            "libri_old": self.lm(self.libri, words, lo_old, hi_old), "libri_new": self.lm(self.libri, new, lo, hi),
            "freq_old": min((math.log1p(self.freq.get(w, 0)) for w in old), default=-1),
            "freq_new": min((math.log1p(self.freq.get(w, 0)) for w in rep), default=-1),
            "pos": i1 / max(len(words), 1), "at_start": int(i1 == 0), "at_end": int(i2 >= len(words)),
            "length": len(words),
        }
        f["ami_gain"] = f["ami_new"] - f["ami_old"]
        f["libri_gain"] = f["libri_new"] - f["libri_old"]
        po, pn = self.pron(old), self.pron(rep)
        f["sound"] = phrases.distance(po, pn) / max(len(po), len(pn), 1) if po is not None and pn is not None else -1
        prev_tag = tags[i1 - 1] if i1 > 0 else "NONE"
        old_tag = tags[i1] if i1 < i2 else "NONE"
        next_tag = tags[i2] if i2 < len(tags) else "NONE"
        new_tag = self.lex.get(rep[0], "OTHER") if rep else "NONE"
        for name, t in (("prev", prev_tag), ("old", old_tag), ("next", next_tag), ("new", new_tag)):
            t = t.split("+")[0]
            t = t if t in TAGS else "OTHER"
            for tt in TAGS:
                f[f"{name}_{tt}"] = int(t == tt)
        return f


def build(rows, featurer):
    """Per segment: tokens, reference, candidates with features and single-edit error change."""
    msgs = [(i, m) for i, r in enumerate(rows) for m in r["messages"]]
    texts = [m["text"] for _, m in msgs]
    rule_marks = grammar.check_all(texts) if texts else []
    gtoks = [grammar.tokens(t) for t in texts]
    tagged = tag([[w for w, _, _ in ts] for ts in gtoks], grammar.TAGGER) if texts else []
    segs = [{"clip": r["clip"], "cluster": r["cluster"], "set": r["set"], "ref": ref_tokens(r["ref"]),
             "words": [], "cands": []} for r in rows]
    for (i, m), rm, gt, tg in zip(msgs, rule_marks, gtoks, tagged):
        toks, words, shown_score, cands, level, ctx = message_candidates(
            m["text"], m.get("hypotheses", []), m.get("marks", {}), {k: rm[k] for k in GRAMMAR_RULES})
        tags = []
        for _, ts, _ in toks:
            t = next((tg[k] for k, (_, gs, ge) in enumerate(gt) if gs <= ts < ge), "OTHER")
            tags.append(t[0] if isinstance(t, tuple) else t)
        seg = segs[i]
        off = len(seg["words"])
        nh = len(m.get("hypotheses", []))
        for key, c in cands.items():
            if all(w in FILLERS for w in words[key[0]:key[1]] + list(key[2])):
                continue
            f = featurer.features(words, tags, level, shown_score, nh, key, c)
            i1, i2 = key[0], key[1]
            f["disputed"] = max(ctx["touched"][i1:max(i2, i1 + 1)]) / max(nh, 1)
            f["top_gap"], f["spread"], f["shown_is_top"] = ctx["top_gap"], ctx["spread"], ctx["shown_is_top"]
            f["edge_ins"] = int(i1 == i2 and (i1 == 0 or i1 >= len(words)))
            f["n_hyps"] = nh
            seg["cands"].append({"edit": (key[0] + off, key[1] + off, list(key[2])), "f": f})
        seg["words"] += words
    for seg in segs:
        base = errors(seg["ref"], seg["words"])
        seg["errors"] = base
        for c in seg["cands"]:
            c["delta"] = errors(seg["ref"], apply(seg["words"], [c["edit"]])) - base
    return segs


SWAPS = {"a": "an", "an": "a", "their": "there", "there": "their", "your": "you're", "you're": "your", "its": "it's",
         "it's": "its", "then": "than", "than": "then", "to": "too", "too": "to", "were": "where", "where": "were"}


def synthetic_rows(n=6000, seed=481):
    """AMI reference sentences from the training meetings with one grammar error each, written as the engine writes."""
    import random
    rng = random.Random(seed)
    rows = [r for r in map(json.loads, open(OUT / "corpus-ami/meta.jsonl"))]
    rng.shuffle(rows)
    out = []
    for m in rows:
        words = m["ref"].lower().split()
        spots = [i for i, w in enumerate(words) if w in SWAPS or (len(w) > 3 and (w.endswith("s") or w.endswith("ed")))]
        if len(words) < 4 or not spots:
            continue
        i = rng.choice(spots)
        w = words[i]
        words[i] = SWAPS.get(w) or (w[:-1] if w.endswith("s") else w[:-2])
        out.append({"clip": "syn." + m["clip"], "set": "synthetic", "cluster": m["meeting"], "ref": m["ref"],
                    "messages": [{"text": " ".join(words), "hypotheses": [], "marks": {}}]})
        if len(out) >= n:
            break
    return out


def sets():
    rows = load()
    ed = [r for r in rows if r["set"] == "edacc"]
    return {
        "ami": lambda: ami_rows(),
        "edacc_train": lambda: [r for r in ed if r["part"] == "test"],
        "edacc_dev": lambda: [r for r in ed if r["part"] == "dev"],
        "edacc_val": lambda: validation_rows(),
        "vctk": lambda: [r for r in rows if r["set"] == "vctk"],
        "synthetic": lambda: synthetic_rows(),
    }


def cached(name):
    return pickle.load(open(OUT / f"cands-{name}{TAG}.pkl", "rb"))


def features_cmd(names):
    featurer = Featurer()
    for name, get in sets().items():
        if names and name not in names:
            continue
        segs = build(get(), featurer)
        pickle.dump(segs, open(OUT / f"cands-{name}{TAG}.pkl", "wb"))
        n = sum(len(s["cands"]) for s in segs)
        print(f"{name}: {len(segs)} segments, {n} candidates, helpful {sum(c['delta'] < 0 for s in segs for c in s['cands'])},"
              f" harmful {sum(c['delta'] > 0 for s in segs for c in s['cands'])}", flush=True)


def choose(seg, scores, threshold):
    taken = []
    for c, p in sorted(zip(seg["cands"], scores), key=lambda x: -x[1]):
        if p < threshold:
            break
        if any(overlaps(c["edit"], t) for t in taken):
            continue
        taken.append(c["edit"])
    return taken


def evaluate(segs, scores_per_seg, threshold):
    res = {"segments": len(segs), "ref_words": sum(len(s["ref"]) for s in segs), "before": 0, "after": 0,
           "better": 0, "worse": 0, "changed": 0, "applied": 0, "per_seg": []}
    for s, sc in zip(segs, scores_per_seg):
        taken = choose(s, sc, threshold)
        after = errors(s["ref"], apply(s["words"], taken)) if taken else s["errors"]
        d = after - s["errors"]
        res["before"] += s["errors"]
        res["after"] += after
        res["applied"] += len(taken)
        res["changed"] += bool(taken)
        res["better"] += d < 0
        res["worse"] += d > 0
        res["per_seg"].append((s["cluster"], d, len(s["ref"])))
    res["net"] = res["after"] - res["before"]
    res["rate_before"] = 100 * res["before"] / res["ref_words"]
    res["rate_after"] = 100 * res["after"] / res["ref_words"]
    res["worse_share"] = 100 * res["worse"] / res["segments"]
    return res


def interval(per_seg):
    return cluster_bootstrap(per_seg, [k for k, _, _ in per_seg], lambda xs: sum(d for _, d, _ in xs))


def ceiling_cmd():
    for name in ("edacc_dev", "edacc_train", "ami", "edacc_val", "vctk"):
        try:
            segs = cached(name)
        except FileNotFoundError:
            continue
        oracle = [[-c["delta"] for c in s["cands"]] for s in segs]
        r = evaluate(segs, oracle, 0.5)
        hyp_only = [[-c["delta"] if c["f"]["from_hyps"] else -9 for c in s["cands"]] for s in segs]
        rh = evaluate(segs, hyp_only, 0.5)
        print(f"{name}: {r['segments']} segments, error rate {r['rate_before']:.2f}% -> oracle {r['rate_after']:.2f}% "
              f"(guesses only {rh['rate_after']:.2f}%); helpful candidates in {sum(any(c['delta'] < 0 for c in s['cands']) for s in segs)} segments")


THRESHOLDS = [round(0.30 + 0.025 * k, 3) for k in range(28)]


def matrix(segs):
    names = sorted(segs[0]["cands"][0]["f"]) if segs and segs[0]["cands"] else None
    if names is None:
        names = sorted(next(c["f"] for s in segs for c in s["cands"]))
    X = np.array([[c["f"][n] for n in names] for s in segs for c in s["cands"]], dtype=float)
    y = np.array([c["delta"] < 0 for s in segs for c in s["cands"]], dtype=int)
    return names, X, y


def split_scores(segs, p):
    out, k = [], 0
    for s in segs:
        out.append(p[k:k + len(s["cands"])])
        k += len(s["cands"])
    return out


def model(kind):
    from sklearn.ensemble import HistGradientBoostingClassifier
    from sklearn.linear_model import LogisticRegression
    from sklearn.pipeline import make_pipeline
    from sklearn.preprocessing import StandardScaler
    if kind == "trees":
        return HistGradientBoostingClassifier(max_iter=300, learning_rate=0.05, max_leaf_nodes=15, min_samples_leaf=40,
                                              l2_regularization=1.0, random_state=481)
    return make_pipeline(StandardScaler(), LogisticRegression(max_iter=2000, C=0.5))


def pick_threshold(results):
    """Lowest net errors among thresholds that keep worse segments at most 1% and at most half the better ones."""
    ok = [r for r in results if r["worse_share"] <= 1.0 and r["worse"] <= 0.5 * max(r["better"], 1) and r["applied"]]
    pool = ok or results
    return min(pool, key=lambda r: (r["net"], -r["threshold"]))


def train_eval(train_names, dev_name, kind):
    train = [s for n in train_names for s in cached(n)]
    dev = cached(dev_name)
    names, X, y = matrix(train)
    m = model(kind).fit(X, y)
    _, Xd, yd = matrix(dev)
    p = m.predict_proba(Xd)[:, 1]
    per = split_scores(dev, p)
    results = []
    for t in THRESHOLDS:
        r = evaluate(dev, per, t)
        r["threshold"] = t
        results.append(r)
    best = pick_threshold(results)
    return m, names, results, best


def dev_cmd(variants):
    out = {}
    for label, train_names, kind in variants:
        m, names, results, best = train_eval(train_names, "edacc_dev", kind)
        lo, hi = interval(best["per_seg"])
        out[label] = {"train": train_names, "kind": kind, "threshold": best["threshold"],
                      "summary": {k: v for k, v in best.items() if k != "per_seg"}, "net_interval": [lo, hi],
                      "curve": [{k: v for k, v in r.items() if k != "per_seg"} for r in results]}
        print(f"{label}: threshold {best['threshold']}, errors {best['rate_before']:.3f}% -> {best['rate_after']:.3f}%, "
              f"net {best['net']:+d} ({lo:+.0f} to {hi:+.0f}), better {best['better']}, worse {best['worse']} "
              f"({best['worse_share']:.2f}%), applied {best['applied']}", flush=True)
        pickle.dump((m, names), open(OUT / f"model-{label}.pkl", "wb"))
    json.dump(out, open(OUT / "dev.json", "w"), indent=1)


def export(m, names, segs, path):
    """The trees as flat arrays, plus every candidate's features and Python's probability, for the phone benchmark."""
    trees = []
    for (t,) in m._predictors:
        n = t.nodes
        trees.append({"f": n["feature_idx"].tolist(), "t": n["num_threshold"].tolist(), "l": n["left"].tolist(),
                      "r": n["right"].tolist(), "leaf": n["is_leaf"].astype(int).tolist(), "v": n["value"].tolist(),
                      "ml": n["missing_go_to_left"].astype(int).tolist()})
    model = {"baseline": float(np.ravel(m._baseline_prediction)[0]), "features": names, "trees": trees}
    every, X, _ = matrix(segs)
    X = X[:, [every.index(n) for n in names]]
    p = m.predict_proba(X)[:, 1]
    (path / "tree-model.json").write_text(json.dumps(model))
    with open(path / "tree-features.csv", "w") as fh:
        for row, q in zip(X, p):
            fh.write(",".join(repr(float(v)) for v in row) + f",{float(q)!r}\n")
    return len(trees), sum(len(t["f"]) for t in trees)


def keep_fn(spec):
    import ablate
    G = ablate.GROUPS
    plus = spec.get("plus", [])
    return lambda n: any(G[g](n) for g in plus) or not any(g(n) for g in G.values())


def tree_model(params):
    from sklearn.ensemble import HistGradientBoostingClassifier
    return HistGradientBoostingClassifier(**params)


def cv_threshold(train, cols, params, pick=None):
    names, X, y = matrix(train)
    X = X[:, cols]
    groups = sorted({s["cluster"] for s in train})
    fold = {g: i % 5 for i, g in enumerate(groups)}
    segfold = np.array([fold[s["cluster"]] for s in train for _ in s["cands"]])
    oof = np.zeros(len(y))
    for k in range(5):
        oof[segfold == k] = tree_model(params).fit(X[segfold != k], y[segfold != k]).predict_proba(X[segfold == k])[:, 1]
    scored = list(zip(train, split_scores(train, oof)))
    if pick is not None:
        scored = [(s, sc) for s, sc in scored if s["set"] in pick]
    res = []
    for t in THRESHOLDS:
        r = evaluate([s for s, _ in scored], [sc for _, sc in scored], t)
        r["threshold"] = t
        res.append(r)
    return pick_threshold(res)["threshold"]


def final_cmd():
    """Held-out scoring, once, with the settings frozen in frozen.json before this runs."""
    from common import FILLERS as F
    frozen = json.load(open(OUT / "frozen.json"))
    train = [s for n in frozen["train"] for s in cached(n)]
    names, X, y = matrix(train)
    keep = keep_fn(frozen["features"])
    cols = [i for i, n in enumerate(names) if keep(n)]
    t = cv_threshold(train, cols, frozen["params"], frozen.get("threshold_from"))
    m = tree_model(frozen["params"]).fit(X[:, cols], y)
    pickle.dump((m, [names[i] for i in cols], t), open(OUT / f"model-final{TAG}.pkl", "wb"))
    out = {"frozen": frozen, "threshold": t, "features": [names[i] for i in cols]}
    nf = lambda ws: [w for w in ws if w not in F]
    for name in ("edacc_val", "vctk"):
        segs = cached(name)
        _, Xh, _ = matrix(segs)
        per = split_scores(segs, m.predict_proba(Xh[:, cols])[:, 1])
        r = evaluate(segs, per, t)
        lo, hi = interval(r["per_seg"])
        ex = {"better": [], "worse": []}
        nf_net = 0
        for s, sc in zip(segs, per):
            taken = choose(s, sc, t)
            if not taken:
                continue
            new = apply(s["words"], taken)
            d = errors(s["ref"], new) - s["errors"]
            nf_net += errors(nf(s["ref"]), nf(new)) - errors(nf(s["ref"]), nf(s["words"]))
            k = "better" if d < 0 else "worse" if d > 0 else None
            if k and len(ex[k]) < 15:
                ex[k].append({"edits": [[" ".join(s["words"][a:b]), " ".join(rep)] for a, b, rep in taken],
                              "shown": " ".join(s["words"]), "corrected": " ".join(new), "reference": " ".join(s["ref"])})
        out[name] = {**{k: v for k, v in r.items() if k != "per_seg"}, "net_interval": [lo, hi],
                     "net_without_fillers": nf_net, "examples": ex}
        print(f"{name}: {r['rate_before']:.3f}% -> {r['rate_after']:.3f}%, net {r['net']:+d} ({lo:+.0f} to {hi:+.0f}), "
              f"better {r['better']}, worse {r['worse']} ({r['worse_share']:.2f}%), applied {r['applied']}, "
              f"net without fillers {nf_net:+d}, threshold {t}", flush=True)
    json.dump(out, open(OUT / f"final{TAG}.json", "w"), indent=1)


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "features":
        features_cmd(sys.argv[2:])
    elif cmd == "ceiling":
        ceiling_cmd()
    elif cmd == "final":
        final_cmd()
    elif cmd == "dev":
        have = lambda n: (OUT / f"cands-{n}.pkl").exists()
        combos = [["edacc_train"]]
        if have("ami"):
            combos += [["ami"], ["edacc_train", "ami"]]
        if have("synthetic"):
            combos += [c + ["synthetic"] for c in list(combos)]
        dev_cmd([(f"{kind}-{'+'.join(tr)}", tr, kind) for kind in ("trees", "logistic") for tr in combos])
