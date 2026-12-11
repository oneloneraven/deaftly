"""Spike #453: sentence context to reduce false and missed marks (docs/spikes/453-context-marking/plan.md).

Usage:
  context.py tune     grids for X2, X2-1, X2-2 and X3 on EdAcc dev; writes work/context-tune.json
  context.py final    chosen settings and X1, X1+X2+X3 on test and VCTK; writes work/context-final.json
"""
import collections
import copy
import json
import re
import sys

import jiwer
import numpy as np

from baseline import marking
from common import LEVELS, SCOWL, WORK, cluster_bootstrap, words
from marker import WORD, is_word, mark
from rescore import rows_for

sys.path.insert(0, str(WORK.parents[1] / "stt-spike"))
from phrases import Ngrams  # noqa: E402

LM_PATH = WORK.parents[1] / "stt-spike/dl/librispeech-lm/3-gram.pruned.1e-7.arpa.gz"
THETA = (0, 0.25, 0.5, 1, 1.5, 2, 3)
KS = (3, 5, 10)
X2_RECALL_LOSS = 0.01
X3_FALSE_ALARM_GAIN = 0.002


def x1_levels():
    """The shipped list plus SCOWL en_GB abbreviations up to level 60."""
    levels = dict(LEVELS)
    for f in SCOWL.iterdir():
        m = re.match(r"(english|british|british_variant_1)-abbreviations\.(\d+)$", f.name)
        if m and int(m.group(2)) <= 60:
            for w in f.read_text(encoding="latin-1").split("\n"):
                w = w.strip().lower()
                if w:
                    levels[w] = min(levels.get(w, 99), int(m.group(2)))
    return levels


class Context:
    def __init__(self):
        self.lm = Ngrams(LM_PATH)

    def score(self, heard, first, last, replacement=None):
        """Mean log10 probability of the trigram windows containing any word of heard[first..last], optionally replaced."""
        new = heard[:first] + (replacement if replacement is not None else heard[first:last + 1]) + heard[last + 1:]
        seq = ["<s>"] + new + ["</s>"]
        span_end = first + (len(replacement) if replacement is not None else last - first + 1)
        positions = sorted({p for k in range(first + 1, span_end + 1) for p in (k, k + 1, k + 2) if 1 <= p < len(seq)})
        if not positions:
            positions = [min(first + 1, len(seq) - 1)]
        return float(np.mean([self.lm.logp(seq[p], seq[max(0, p - 2):p]) for p in positions]))


def heard_words(text):
    return [t.group().lower() for t in WORD.finditer(text)]


def confusion_pairs(rows, k):
    """Real-word pairs where one was heard as the other at least k times on these rows, in both directions."""
    count = collections.Counter()
    for r in rows:
        ref, hyp = words(r["ref"]), words(" ".join(m["text"] for m in r["messages"]))
        if not ref or not hyp:
            continue
        for ch in jiwer.process_words(" ".join(ref), " ".join(hyp)).alignments[0]:
            if ch.type == "substitute":
                for a, b in zip(ref[ch.ref_start_idx:ch.ref_end_idx], hyp[ch.hyp_start_idx:ch.hyp_end_idx]):
                    if a != b and is_word(a, LEVELS) and is_word(b, LEVELS):
                        count[(b, a)] += 1
    pairs = collections.defaultdict(set)
    for (heard, said), n in count.items():
        if n >= k:
            pairs[heard].add(said)
            pairs[said].add(heard)
    return pairs


def features(rows, ctx, levels, pairs):
    """Per message: shipped-rule spans (with recorded alternatives) and the context scores X2 and X3 need."""
    out = []
    for r in rows:
        msgs = []
        for m in r["messages"]:
            heard = heard_words(m["text"])
            recorded = {(s["start"], s["end"]): s["alternatives"] for s in m["marks"]["Tight"]}
            spans = []
            for s in mark(m["text"], m["hypotheses"], "Tight", levels):
                s = dict(s, alternatives=recorded.get((s["start"], s["end"])))
                if s["rules"] == {2} and s["alternatives"] is not None:
                    s["c_shown"] = ctx.score(heard, s["first"], s["last"])
                    alts = [heard_words(a) for a in s["alternatives"] if heard_words(a)]
                    s["c_alt"] = max((ctx.score(heard, s["first"], s["last"], a) for a in alts), default=None)
                spans.append(s)
            covered = {i for s in spans for i in range(s["first"], s["last"] + 1)}
            cand = []
            for i, w in enumerate(heard):
                if i in covered or w not in pairs:
                    continue
                c_shown = ctx.score(heard, i, i)
                scored = sorted(((ctx.score(heard, i, i, [p]), p) for p in pairs[w]), reverse=True)
                cand.append({"index": i, "c_shown": c_shown, "partners": scored})
            msgs.append({"spans": spans, "candidates": cand, "tokens": [(t.start(), t.end()) for t in WORD.finditer(m["text"])]})
        out.append(msgs)
    return out


def vetoed(s, variant, t1, t2):
    if s["rules"] != {2} or "c_shown" not in s:
        return False
    test1 = s["c_shown"] >= t1
    test2 = s["c_alt"] is None or s["c_shown"] - s["c_alt"] >= t2
    return {"X2": test1 and test2, "X2-1": test1, "X2-2": test2}[variant]


def apply(rows, feats, veto=None, add=None):
    """Rows with Tight marks rebuilt: veto = (variant, t1, t2) removes marks; add = theta3 adds confusion-set marks."""
    out = []
    for r, msgs in zip(rows, feats):
        r2 = copy.deepcopy(r)
        for m, f in zip(r2["messages"], msgs):
            keep = [s for s in f["spans"] if not (veto and vetoed(s, *veto))]
            marks = [{"start": s["start"], "end": s["end"], "alternatives": s["alternatives"] or []} for s in keep]
            if add is not None:
                for c in f["candidates"]:
                    best, _ = c["partners"][0]
                    if best - c["c_shown"] >= add:
                        a, b = f["tokens"][c["index"]]
                        marks.append({"start": a, "end": b, "alternatives": [p for _, p in c["partners"][:3]]})
            m["marks"]["Tight"] = sorted(marks, key=lambda x: x["start"])
        out.append(r2)
    return out


def rates(rows):
    c = marking(rows)["Tight"]
    return {"false_alarm": c["right_marked"] / max(c["words"] - c["wrong"], 1), "errors_marked": c["wrong_marked"] / max(c["wrong"], 1),
            "precision": c["marks_on_wrong"] / max(c["marks"], 1), "marks": c["marks"],
            "top1": c["suggest_top1"] / max(c["marked_sub"], 1), "top3": c["suggest_top3"] / max(c["marked_sub"], 1)}


def per_row(rows):
    out = []
    for r in rows:
        c = marking([r])["Tight"]
        out.append((c["right_marked"], c["words"] - c["wrong"], c["wrong_marked"], c["wrong"]))
    return out


def compare(rows, base, new):
    """Differences of the two measures, variant minus shipped, with 95% cluster bootstrap intervals."""
    b, n = per_row(base), per_row(new)
    items = list(zip(b, n))
    clusters = [r["cluster"] for r in rows]

    def diff(sample, i, j):
        nb = sum(x[0][i] for x in sample) / max(sum(x[0][j] for x in sample), 1)
        nn = sum(x[1][i] for x in sample) / max(sum(x[1][j] for x in sample), 1)
        return nn - nb

    res = {"base": rates(base), "new": rates(new)}
    for name, i, j in (("false_alarm", 0, 1), ("errors_marked", 2, 3)):
        res[f"{name}_diff"] = diff(items, i, j)
        res[f"{name}_ci"] = cluster_bootstrap(items, clusters, lambda s, i=i, j=j: diff(s, i, j))
    return res


def tune():
    rows = rows_for("dev")
    ctx = Context()
    base = rates(rows)
    out = {"base": base, "grid": [], "chosen": {}}
    pair_sets = {k: confusion_pairs(rows, k) for k in KS}
    feats0 = features(rows, ctx, LEVELS, pair_sets[KS[0]])
    shown = [s["c_shown"] for msgs in feats0 for f in msgs for s in f["spans"] if "c_shown" in s]
    t1s = [float(np.percentile(shown, p)) for p in range(10, 100, 10)]
    out["theta1"] = t1s
    grid = {"X2": [(a, b) for a in t1s for b in THETA], "X2-1": [(a, None) for a in t1s], "X2-2": [(None, b) for b in THETA]}
    for variant, settings in grid.items():
        for t1, t2 in settings:
            r = rates(apply(rows, feats0, veto=(variant, t1 if t1 is not None else -99, t2 if t2 is not None else -99)))
            out["grid"].append({"variant": variant, "t1": t1, "t2": t2, **r})
        ok = [g for g in out["grid"] if g["variant"] == variant and g["errors_marked"] >= base["errors_marked"] - X2_RECALL_LOSS]
        out["chosen"][variant] = min(ok, key=lambda g: (g["false_alarm"], -(g["t1"] or -99), -(g["t2"] or -99))) if ok else None
        print(variant, out["chosen"][variant], flush=True)
    for k in KS:
        feats = feats0 if k == KS[0] else features(rows, ctx, LEVELS, pair_sets[k])
        for t3 in THETA:
            r = rates(apply(rows, feats, add=t3))
            out["grid"].append({"variant": "X3", "k": k, "t3": t3, "pairs": sum(len(v) for v in pair_sets[k].values()) // 2, **r})
    ok = [g for g in out["grid"] if g["variant"] == "X3" and g["false_alarm"] <= base["false_alarm"] + X3_FALSE_ALARM_GAIN]
    out["chosen"]["X3"] = max(ok, key=lambda g: (g["errors_marked"], g["k"], g["t3"])) if ok else None
    print("X3", out["chosen"]["X3"], flush=True)
    print("base", base)
    json.dump(out, open(WORK / "context-tune.json", "w"), indent=1)


def final():
    tuned = json.load(open(WORK / "context-tune.json"))
    ch = tuned["chosen"]
    dev = rows_for("dev")
    ctx = Context()
    k = ch["X3"]["k"] if ch["X3"] else KS[0]
    pairs = confusion_pairs(dev, k)
    lv1 = x1_levels()
    out = {"chosen": ch, "pairs": sum(len(v) for v in pairs.values()) // 2, "results": {}}
    for part in ("test", "vctk"):
        rows = rows_for(part)
        f0 = features(rows, ctx, LEVELS, pairs)
        f1 = features(rows, ctx, lv1, pairs)
        variants = {"X1": apply(rows, f1)}
        for v in ("X2", "X2-1", "X2-2"):
            if ch[v]:
                g = ch[v]
                variants[v] = apply(rows, f0, veto=(v, g["t1"] if g["t1"] is not None else -99, g["t2"] if g["t2"] is not None else -99))
        if ch["X3"]:
            variants["X3"] = apply(rows, f0, add=ch["X3"]["t3"])
        if ch["X2"] and ch["X3"]:
            g = ch["X2"]
            variants["X1+X2+X3"] = apply(rows, f1, veto=("X2", g["t1"], g["t2"]), add=ch["X3"]["t3"])
        for name, new in variants.items():
            out["results"].setdefault(name, {})[part] = compare(rows, rows, new)
            print(part, name, json.dumps(out["results"][name][part]), flush=True)
    json.dump(out, open(WORK / "context-final.json", "w"), indent=1)


if __name__ == "__main__":
    {"tune": tune, "final": final}[sys.argv[1]]()
