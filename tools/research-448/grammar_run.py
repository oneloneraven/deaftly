"""Spike #466: score the grammar rules (docs/spikes/466-grammar-check/plan.md).

Usage:
  grammar_run.py dev      development data: EdAcc test, AMI ES and IS; writes work/466/dev.json
  grammar_run.py final    held-out data: EdAcc validation, AMI TS, EN, IN and IB, VCTK; writes work/466/final.json
"""
import bisect
import html
import json
import re
import sys
import zipfile

import numpy as np

from common import WORK
from dataset import load
from grammar import RULES, WORD, ambiguous_names, check_all, languagetool
from tagger import tag
import grammar
from ewt import sentences as ewt_sentences
from grammar_score import compare, counts, rates, ref_tokens
from common import SEED
from marker import MARGINS
from veto import MARGIN_GRID, preps_for, validation_rows, with_marks

AMI = WORK.parents[1] / "stt-spike/dl/ami/ami_public_manual_1.6.2.zip"
MARKING = ("G1", "G2", "G3", "G4", "G5", "G6", "G7", "LT", "LTall")
SERIES = {"dev": ("ES", "IS"), "final": ("TS", "EN", "IN", "IB")}


def ami_sentences(series):
    """Cased sentences per speaker from the AMI word files, as (meeting, words) with punctuation removed."""
    out = []
    with zipfile.ZipFile(AMI) as z:
        for name in sorted(n for n in z.namelist() if n.startswith("words/") and n.endswith(".words.xml")):
            meeting = name.split("/")[1].split(".")[0]
            if meeting[:2] not in series:
                continue
            cur = []
            for line in z.read(name).decode("utf8").splitlines():
                if "<w " not in line or 'trunc="true"' in line:
                    continue
                text = html.unescape(re.sub(r"<[^>]+>", "", line)).strip()
                if 'punc="true"' in line:
                    if text in (".", "?", "!") and cur:
                        out.append((meeting, cur))
                        cur = []
                    continue
                if text:
                    cur.append(text)
            if cur:
                out.append((meeting, cur))
    return out


FIELDS = ("right_marked", "correct", "wrong_marked", "wrong")


def by_cluster(per_row, clusters):
    """Per conversation, summed counts as an array: [cluster, field]."""
    keys = sorted(set(clusters))
    at = {k: i for i, k in enumerate(keys)}
    out = np.zeros((len(keys), len(FIELDS)))
    for c, k in zip(per_row, clusters):
        out[at[k]] += [c["right_marked"], c["words"] - c["wrong"], c["wrong_marked"], c["wrong"]]
    return out


def gain(new, curve, weights=None):
    """Errors marked by the variant minus the shipped curve's errors marked at the variant's false-alarm rate, linearly
    interpolated between neighbouring margins. new is [cluster, field]; curve is [margin, cluster, field]; weights
    resample clusters. None if the variant's false-alarm rate is outside the curve."""
    w = np.ones(new.shape[0]) if weights is None else weights
    n = w @ new
    c = np.einsum("k,mkf->mf", w, curve)
    fa, em = n[0] / max(n[1], 1), n[2] / max(n[3], 1)
    cfa, cem = c[:, 0] / np.maximum(c[:, 1], 1), c[:, 2] / np.maximum(c[:, 3], 1)
    order = np.argsort(cfa)
    if not cfa.min() <= fa <= cfa.max():
        return None
    return float(em - np.interp(fa, cfa[order], cem[order]))


def gain_interval(new, curve, n=10_000, seed=SEED):
    """95% cluster bootstrap interval of gain(); resamples where the variant falls outside the curve are counted."""
    rng = np.random.default_rng(seed)
    k = new.shape[0]
    vals, outside = [], 0
    for _ in range(n):
        g = gain(new, curve, np.bincount(rng.integers(0, k, k), minlength=k).astype(float))
        if g is None:
            outside += 1
        else:
            vals.append(g)
    return [float(np.percentile(vals, 2.5)), float(np.percentile(vals, 97.5)), outside]


def marking(rows, found):
    """Per rule: the shipped Tight marks plus the rule's, against Tight alone and against the shipped curve; and the
    rule's own marks. Tight and the curve are recomputed from the phone's hypotheses (veto.py), so both sides match."""
    preps = preps_for(rows)
    curve_rows = [with_marks(rows, preps, g) for g in MARGIN_GRID]
    tight_rows = with_marks(rows, preps, MARGINS["Tight"])
    tight = lambda m: [(k["start"], k["end"], None) for k in m["marks"]["Tight"]]
    curve = [[counts(r, tight) for r in rs] for rs in curve_rows]
    base = [counts(r, tight) for r in tight_rows]
    res = {"tight": rates(base), "curve": [{"margin": g, **rates(c)} for g, c in zip(MARGIN_GRID, curve)]}
    clusters = [r["cluster"] for r in rows]
    curve_k = np.stack([by_cluster(c, clusters) for c in curve])
    for rule in MARKING:
        def with_rule(m, rule=rule):
            return tight(m) + [(s, e, f) for s, e, f, _ in found[m["text"]][rule]]

        def only(m, rule=rule):
            return [(s, e, f) for s, e, f, _ in found[m["text"]][rule]]

        new = [counts(r, with_rule) for r in tight_rows]
        new_k = by_cluster(new, clusters)
        g = gain(new_k, curve_k)
        boot = gain_interval(new_k, curve_k) if g is not None else None
        res[rule] = {"added": compare(rows, base, new), "curve_gain": g, "curve_gain_ci": boot,
                     "alone": rates([counts(r, only) for r in tight_rows])}
    return res


def firing(texts):
    """Marks per 1,000 words when the rules run on correct text written as the engine writes it."""
    found = check_all(texts)
    for f, lt in zip(found, languagetool(texts)):
        f.update(lt)
    words = sum(len(t.split()) for t in texts)
    out = {"words": words}
    for rule in (*RULES, "G8", "LT", "LTall"):
        n = sum(len(f[rule]) for f in found)
        out[rule] = {"marks": n, "per_1000": 1000 * n / max(words, 1)}
    return out, found


def engine_form(words):
    return " ".join(w.lower() for w in words)


def word_index(text):
    """Maps a character offset to the index of the space-separated word that contains it."""
    starts = [m.start() for m in re.finditer(r"\S+", text)]
    return lambda pos: bisect.bisect_right(starts, pos) - 1


def possessives(sentences):
    """Per sentence, the word positions that are possessives: "teachers'", or "teacher's" where the tagger reads the
    "'s" as possessive (NOUN+PART) rather than "is" or "has" (NOUN+AUX)."""
    tags = tag([ws for _, ws in sentences])
    return [{i for i, (w, g) in enumerate(zip(ws, tg)) if re.fullmatch(r"[A-Za-z]+s'", w)
             or (w.lower().endswith("'s") and g.endswith("+PART"))} for (_, ws), tg in zip(sentences, tags)]


def restoration(sentences):
    """G1 on text with possessive apostrophes removed; G8 on the original lowercased, compared at the same character offsets. Precision and recall against the original.
    G1 is right on detection if it marks a possessive, and right on its fix if the fix is the original word."""
    poss = possessives(sentences)
    plain = [engine_form([re.sub(r"(?i)'s$", "s", w).rstrip("'") if i in p else w for i, w in enumerate(ws)])
             for (_, ws), p in zip(sentences, poss)]
    found = check_all(plain)
    res = {}
    found_right = fix_right = fires = 0
    want = sum(len(p) for p in poss)
    for (_, ws), p, text, f in zip(sentences, poss, plain, found):
        word_at = word_index(text)
        for s, e, fix, _ in f["G1"]:
            fires += 1
            i = word_at(s)
            found_right += i in p
            fix_right += i in p and ws[i].lower() == fix.lower()
    res["G1"] = {"instances": want, "plural_instances": sum(1 for _, ws in sentences for w in ws if re.fullmatch(r"[A-Za-z]+s'", w)),
                 "fires": fires, "right": found_right, "fix_right": fix_right, "precision": found_right / max(fires, 1),
                 "fix_precision": fix_right / max(fires, 1), "recall": found_right / max(want, 1)}
    names = ambiguous_names()
    originals = [" ".join(ws) for _, ws in sentences]
    lowered = [engine_form(ws) for _, ws in sentences]
    want = tp = fires = 0
    for orig, f in zip(originals, check_all(lowered)):
        first = WORD.search(orig)
        if not first:
            continue
        for m in WORD.finditer(orig):
            want += m.start() > first.start() and m.group()[:1].isupper() and m.group().lower() in names
        for a, b, fix, _ in f["G8"]:
            if a == first.start():
                continue
            fires += 1
            tp += orig[a:b] == fix
    res["G8"] = {"instances": want, "fires": fires, "right": tp, "precision": tp / max(fires, 1), "recall": tp / max(want, 1)}
    return res


def examples(rows, found, rule, n=40):
    """The rule's marks on EdAcc with the reference, for reading while writing rules (kept out of the repository)."""
    out = []
    for r in rows:
        for m in r["messages"]:
            for s, e, fix, _ in found[m["text"]][rule]:
                out.append({"shown": m["text"], "marked": m["text"][s:e], "fix": fix, "ref": " ".join(ref_tokens(r["ref"]))})
    return out[:n]


def run(which):
    grammar.NAME_PRIOR.update(grammar.name_prior([[w for w, _ in s] for s in ewt_sentences("train")]
                                                 + [ws for _, ws in ami_sentences(("ES",) if which == "dev" else ("ES", "IS"))]))
    if which == "dev":
        rows = [r for r in load() if r["set"] == "edacc"]
        sets = {"edacc": rows}
    else:
        rows = validation_rows()
        sets = {"edacc": rows, "vctk": [r for r in load() if r["set"] == "vctk"]}
    out = {}
    for name, rs in sets.items():
        texts = sorted({m["text"] for r in rs for m in r["messages"]})
        found = dict(zip(texts, check_all(texts)))
        for t, lt in zip(texts, languagetool(texts)):
            found[t].update(lt)
        out[name] = {"marking": marking(rs, found)}
        refs = [" ".join(re.findall(r"[a-z']+", re.sub(r"<[^>]*>", " ", r["ref"].lower()))) for r in rs]
        out[name]["firing_on_references"], _ = firing(refs)
        if which == "dev" and name == "edacc":
            for rule in MARKING:
                (WORK / f"466/examples-{rule}.json").write_text(json.dumps(examples(rs, found, rule), indent=1))
    prior_series = ("ES",) if which == "dev" else ("ES", "IS")
    grammar.NAME_PRIOR.clear()
    grammar.NAME_PRIOR.update(grammar.name_prior([[w for w, _ in s] for s in ewt_sentences("train")]
                                                 + [ws for _, ws in ami_sentences(prior_series)]))
    sentences = ami_sentences(SERIES[which])
    out["ami"] = {"sentences": len(sentences), "firing": firing([engine_form(ws) for _, ws in sentences])[0],
                  "restoration": restoration(sentences)}
    if which == "final":
        vctk = [r["ref"].split() for r in load() if r["set"] == "vctk"]
        out["vctk_text"] = {"restoration": restoration([("vctk", [re.sub(r"[^\w']", "", w) for w in ws if re.sub(r"[^\w']", "", w)]) for ws in vctk])}
    (WORK / f"466/{which}.json").write_text(json.dumps(out, indent=1))
    return out


if __name__ == "__main__":
    res = run(sys.argv[1])
    for name in ("edacc", "vctk"):
        if name in res:
            print(name, "tight", json.dumps(res[name]["marking"]["tight"]))
            for rule in MARKING:
                a = res[name]["marking"][rule]
                cg = a["curve_gain"]
                print(name, rule, "curve gain", "outside the curve" if cg is None else f"{100 * cg:+.3f} {[round(100 * x, 3) for x in a['curve_gain_ci'][:2]]} undefined {a['curve_gain_ci'][2]}")
                print(name, rule, f"FA {100 * a['added']['false_alarm_diff']:+.3f} {[round(100 * x, 3) for x in a['added']['false_alarm_ci']]}",
                      f"EM {100 * a['added']['errors_marked_diff']:+.3f} {[round(100 * x, 3) for x in a['added']['errors_marked_ci']]}",
                      f"alone marks {a['alone']['marks']} precision {a['alone']['precision']:.2f} fix {a['alone']['fix_right']:.2f} of {a['alone']['fixable']}",
                      f"refs/1000 {res[name]['firing_on_references'][rule]['per_1000']:.2f}")
    print("ami", json.dumps(res["ami"]["firing"]), json.dumps(res["ami"]["restoration"]))
    if "vctk_text" in res:
        print("vctk text", json.dumps(res["vctk_text"]))
