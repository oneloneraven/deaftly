"""Spike #466 product measure: errors in the final transcript after each rule's fixes are applied, and how many
messages each rule makes better or worse. Every message of a segment is fixed, then the messages are joined and
scored against the segment's reference."""
import json
import sys

import jiwer

import grammar
from dataset import load
from ewt import sentences as ewt
from grammar_run import ami_sentences
from grammar_score import ref_tokens, tokens
from veto import validation_rows
from common import WORK

RULES = ("G1", "G2", "G3", "G4", "G5", "G6", "LT", "LTall")


def errors(ref, text):
    hyp = [t for t, _, _ in tokens(text)]
    if not ref:
        return len(hyp)
    o = jiwer.process_words(" ".join(ref), " ".join(hyp) or "<empty>")
    return o.substitutions + o.deletions + o.insertions


def apply(text, marks):
    out, start = text, None
    for s, e, fix, _ in sorted(marks, key=lambda m: -m[0]):
        if fix is None or (start is not None and e > start):
            continue
        out, start = out[:s] + fix + out[e:], s
    return out


def run(name, rows):
    texts = [m["text"] for r in rows for m in r["messages"]]
    found = grammar.check_all(texts)
    for f, lt in zip(found, grammar.languagetool(texts)):
        f.update(lt)
    refs = [ref_tokens(r["ref"]) for r in rows]
    shown = [" ".join(m["text"] for m in r["messages"]) for r in rows]
    base = sum(errors(ref, s) for ref, s in zip(refs, shown))
    words = sum(len(ref) for ref in refs)
    out = {"segments": len(rows), "messages": len(texts), "reference_words": words, "errors_before": base, "rules": {}}
    for rule in RULES:
        i = 0
        res = {"better": 0, "worse": 0, "same": 0, "net_errors": 0, "examples": {"better": [], "worse": []}}
        for r, ref, s in zip(rows, refs, shown):
            fixed = []
            for m in r["messages"]:
                fixed.append(apply(m["text"], [x for x in found[i][rule] if x[2]]))
                i += 1
            new = " ".join(fixed)
            if new == s:
                continue
            d = errors(ref, new) - errors(ref, s)
            k = "better" if d < 0 else "worse" if d > 0 else "same"
            res[k] += 1
            res["net_errors"] += d
            if k != "same" and len(res["examples"][k]) < 10:
                res["examples"][k].append({"shown": s, "fixed": new, "reference": " ".join(ref)})
        res["error_rate_before"] = round(100 * base / words, 3)
        res["error_rate_after"] = round(100 * (base + res["net_errors"]) / words, 3)
        out["rules"][rule] = res
        print(f"{name} {rule}: changed {res['better'] + res['worse'] + res['same']} segments, better {res['better']}, "
              f"worse {res['worse']}, same {res['same']}, net errors {res['net_errors']:+d}, "
              f"error rate {res['error_rate_before']}% -> {res['error_rate_after']}%", flush=True)
    return out


def main():
    grammar.NAME_PRIOR.update(grammar.name_prior([[w for w, _ in s] for s in ewt("train")]
                                                 + [ws for _, ws in ami_sentences(("ES", "IS"))]))
    rows = load()
    sets = {"edacc_test_development": [r for r in rows if r["set"] == "edacc"],
            "edacc_validation_held_out": validation_rows(),
            "vctk": [r for r in rows if r["set"] == "vctk"]}
    result = {name: run(name, rs) for name, rs in sets.items()}
    (WORK / "466/apply.json").write_text(json.dumps(result, indent=1))


if __name__ == "__main__":
    sys.exit(main())
