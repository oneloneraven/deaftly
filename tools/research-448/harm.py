"""Spike #450: rescoring variants that aim to harm fewer messages (docs/spikes/450-rescoring-harm/plan.md).

Usage:
  harm.py tune MODEL                 G, K-T and K-M grids on the dev screening clips; writes work/harm-tune-<model>.json
  harm.py suggest MODEL ROWS         S, suggestion order, on screen/test/vctk; writes work/harm-suggest-<model>-<rows>.json
  harm.py final MODEL                chosen G, K-T, K-M settings on test and VCTK; appends to work/harm-final-log.jsonl
"""
import difflib
import json
import sys
import time

from common import WORK, cluster_bootstrap, counts, sign_test, summary, words
from dataset import shown
from rescore import BETAS, LAMS, cache_path, cased, compare, prefix, rows_for

DELTAS = (0, 0.5, 1, 2, 3, 5, 8)
VARIANTS = ("G", "K-T", "K-M")
HARM_LIMIT = 0.005


def tokens(text):
    """Words of a message with character offsets; each word's key is its normalised form."""
    out, pos = [], 0
    for w in text.split():
        start = text.index(w, pos)
        pos = start + len(w)
        out.append((" ".join(words(w)), start, pos))
    return [t for t in out if t[0]]


def inside_marks(shown_text, hyp_text, spans):
    """True if every word where hyp differs from the shown text lies inside a marked span (edges count for insertions)."""
    a, b = tokens(shown_text), [" ".join(words(w)) for w in hyp_text.split()]
    b = [k for k in b if k]
    ops = difflib.SequenceMatcher(None, [t[0] for t in a], b, autojunk=False).get_opcodes()
    for tag, i1, i2, _, _ in ops:
        if tag == "equal":
            continue
        if i2 > i1:
            lo, hi = a[i1][1], a[i2 - 1][2]
            if not any(s["start"] <= lo and hi <= s["end"] for s in spans):
                return False
        else:
            points = ([a[i1][1]] if i1 < len(a) else []) + ([a[i1 - 1][2]] if i1 > 0 else [])
            if not any(s["start"] <= p <= s["end"] for p in points for s in spans):
                return False
    return True


def choose(row, cache, lam, beta, variant, delta):
    p = prefix(row, True)
    out = []
    for m in row["messages"]:
        hyps = [h for h in m["hypotheses"] if h["text"]]
        if not hyps:
            out.append(m["text"])
            continue
        total = lambda h: h["score"] + lam * cache[json.dumps([p, cased(h["text"])])] + beta * len(h["text"].split())
        best = max(hyps, key=total)
        current = next((h for h in hyps if h["text"].lower() == m["text"].lower()), None)
        # Without the shown text among the hypotheses no margin can be measured: G keeps it, K lets the marks decide.
        small = total(best) - total(current) <= delta if current is not None else variant == "G"
        if variant == "G":
            keep = small
        else:
            keep = small or not inside_marks(m["text"], best["text"], m["marks"]["Tight" if variant == "K-T" else "Medium"])
        out.append(m["text"] if keep else best["text"])
    return " ".join(out)


def evaluate(rows, cache, lam, beta, variant, delta):
    base, new = [], []
    for r in rows:
        ref = words(r["ref"])
        base.append(counts(ref, words(shown(r))))
        new.append(counts(ref, words(choose(r, cache, lam, beta, variant, delta))))
    return base, new


def tune(model):
    cache = json.load(open(cache_path(model, True)))
    rows = rows_for("screen")
    out = {"model": model, "rows": "screen", "clips": len(rows), "grid": [], "chosen": {}}
    for variant in VARIANTS:
        for lam in LAMS[1:]:
            for beta in BETAS:
                for delta in DELTAS:
                    base, new = evaluate(rows, cache, lam, beta, variant, delta)
                    harmed = sum(1 for b, n in zip(base, new) if b["exact"] and not n["exact"])
                    out["grid"].append({"variant": variant, "lam": lam, "beta": beta, "delta": delta,
                                        "everyday_wer": summary(new)["everyday_wer"], "harm_rate": harmed / len(rows)})
        ok = [g for g in out["grid"] if g["variant"] == variant and g["harm_rate"] <= HARM_LIMIT]
        out["chosen"][variant] = min(ok, key=lambda g: (g["everyday_wer"], -g["delta"], g["lam"])) if ok else None
        print(variant, "shown", round(summary(base)["everyday_wer"], 4), "chosen", out["chosen"][variant], flush=True)
    json.dump(out, open(WORK / f"harm-tune-{model}.json", "w"), indent=1)


def final(model):
    chosen = json.load(open(WORK / "harm-tune-SmolLM2-135M-Instruct-Q8_0.gguf.json"))["chosen"]
    cache = json.load(open(cache_path(model, True)))
    entry = {"model": model, "time": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "results": {}}
    for variant, g in chosen.items():
        if g is None:
            continue
        entry["results"][variant] = {"setting": g}
        for part in ("screen", "test", "vctk"):
            rs = rows_for(part)
            base, new = evaluate(rs, cache, g["lam"], g["beta"], variant, g["delta"])
            entry["results"][variant][part] = compare(rs, base, new)
    with open(WORK / "harm-final-log.jsonl", "a") as fh:
        fh.write(json.dumps(entry) + "\n")
    print(json.dumps(entry, indent=1))


def suggest(model, which):
    """S: per Tight mark, does tapping the first alternative lower or raise the message's errors, in the shipped order
    and in the language model's order?"""
    from fastlm import Model

    rows = rows_for(which)
    err = lambda c: c["sub"] + c["del"] + c["ins"]
    marks = []
    with Model(model, n_ctx=1024) as lm:
        for r in rows:
            ref = words(r["ref"])
            p = prefix(r, True)
            texts = [m["text"] for m in r["messages"]]
            before = err(counts(ref, words(" ".join(texts))))
            for i, m in enumerate(r["messages"]):
                for s in m["marks"]["Tight"]:
                    alts = [a for a in s["alternatives"] if a]
                    if not alts:
                        continue
                    tapped = lambda alt: texts[:i] + [m["text"][:s["start"]] + alt + m["text"][s["end"]:]] + texts[i + 1:]
                    after = {a: err(counts(ref, words(" ".join(tapped(a))))) - before for a in alts}
                    lm_first = max(alts, key=lambda a: lm.score(p, cased(tapped(a)[i]))[0])
                    marks.append({"clip": r["clip"], "cluster": r["cluster"], "alternatives": len(alts),
                                  "shipped": after[alts[0]], "model": after[lm_first]})
    rate = lambda ms, k, sign: sum(1 for x in ms if sign * x[k] > 0) / max(len(ms), 1)
    clusters = [x["cluster"] for x in marks]
    res = {"model": model, "rows": which, "marks": len(marks),
           "multi_alternative_marks": sum(1 for x in marks if x["alternatives"] > 1)}
    for name, sign in (("fix", -1), ("harm", 1)):
        res[f"{name}_shipped"] = rate(marks, "shipped", sign)
        res[f"{name}_model"] = rate(marks, "model", sign)
        res[f"{name}_diff_ci"] = cluster_bootstrap(marks, clusters,
                                                   lambda s, k=sign: rate(s, "model", k) - rate(s, "shipped", k))
    better = sum(1 for x in marks if x["model"] < x["shipped"])
    worse = sum(1 for x in marks if x["model"] > x["shipped"])
    res.update(better=better, worse=worse, sign_p=sign_test(better, worse))
    json.dump({"summary": res, "marks": marks}, open(WORK / f"harm-suggest-{model}-{which}.json", "w"))
    print(json.dumps(res, indent=1))


if __name__ == "__main__":
    cmd, model = sys.argv[1], sys.argv[2]
    if cmd == "suggest":
        suggest(model, sys.argv[3])
    else:
        {"tune": tune, "final": final}[cmd](model)
