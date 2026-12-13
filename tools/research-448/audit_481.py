"""Spike #481 audit: every edit the frozen model applied on held-out data, re-scored independently of corr.py's scoring."""
import csv
import json
import pickle
import sys

import corr
from grammar_score import ref_tokens, tokens


def lev(a, b):
    """Plain word-level edit distance, written separately from jiwer."""
    prev = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        cur = [i]
        for j, y in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (x != y)))
        prev = cur
    return prev[-1]


def main():
    m, names, t = pickle.load(open(corr.OUT / "model-final-p1.pkl", "rb"))
    leaks = [n for n in names if n in ("delta",) or "ref" in n]
    print("model features:", len(names), "reference-derived:", leaks or "none")
    raw = {"edacc_val": corr.validation_rows(), "vctk": [r for r in corr.load() if r["set"] == "vctk"]}
    out = corr.OUT / "audit"
    out.mkdir(exist_ok=True)
    for name, rows in raw.items():
        segs = corr.cached(name)
        assert [s["clip"] for s in segs] == [r["clip"] for r in rows], "segment order differs from raw rows"
        every, X, _ = corr.matrix(segs)
        X = X[:, [every.index(n) for n in names]]
        per = corr.split_scores(segs, m.predict_proba(X)[:, 1])
        mismatch_words = mismatch_ref = not_in_hyp = 0
        tot_ref = tot_before = tot_after = better = worse = 0
        edit_rows, seg_rows = [], []
        for r, s, sc in zip(rows, segs, per):
            words, owner, hyps = [], [], []
            for mi, msg in enumerate(r["messages"]):
                w = [x for x, _, _ in tokens(msg["text"])]
                words += w
                owner += [mi] * len(w)
                hyps.append([[x for x, _, _ in tokens(h["text"])] for h in msg.get("hypotheses", [])])
            ref = ref_tokens(r["ref"])
            mismatch_words += words != s["words"]
            mismatch_ref += ref != s["ref"]
            taken = corr.choose(s, sc, t)
            new = corr.apply(words, taken)
            e0, e1 = lev(ref, words), lev(ref, new)
            tot_ref += len(ref); tot_before += e0; tot_after += e1
            better += e1 < e0; worse += e1 > e0
            seg_rows.append([r["clip"], len(ref), e0, e1, e1 - e0, len(taken)])
            prob = {(c["edit"][0], c["edit"][1], tuple(c["edit"][2])): p for c, p in zip(s["cands"], sc)}
            for a, b, rep in sorted(taken):
                mi_choices = {owner[k] for k in (a - 1, a, b - 1, b) if 0 <= k < len(owner)}
                found = False
                for k in mi_choices:
                    idx = [i for i, o in enumerate(owner) if o == k]
                    lo, hi = idx[0], idx[-1] + 1
                    if not (lo <= a and b <= hi):
                        continue
                    mw = words[lo:hi]
                    local = mw[:a - lo] + list(rep) + mw[b - lo:]
                    found |= any(lev(local, h) < lev(mw, h) for h in hyps[k])
                not_in_hyp += not found
                single = lev(ref, corr.apply(words, [(a, b, rep)])) - e0
                kind = "insert" if a == b else "delete" if not rep else "substitute"
                edge = "edge" if a == 0 or b >= len(words) or (a < len(owner) and a > 0 and owner[a] != owner[a - 1]) \
                    or (b > 0 and (b == len(owner) or owner[b] != owner[b - 1])) else "inside"
                edit_rows.append([r["clip"], "/".join(str(k + 1) for k in sorted(mi_choices)), kind, edge,
                                  " ".join(words[a:b]), " ".join(rep), f"{prob[(a, b, tuple(rep))]:.3f}",
                                  "yes" if found else "NO", single, e0, e1,
                                  "better" if e1 < e0 else "worse" if e1 > e0 else "same",
                                  " ".join(words), " ".join(new), " ".join(ref)])
        with open(out / f"{name}-edits.csv", "w", newline="") as fh:
            w = csv.writer(fh)
            w.writerow(["segment", "message", "kind", "position", "removed", "inserted", "probability",
                        "backed by an engine guess for that message", "this edit alone: error change",
                        "segment errors before", "segment errors after", "segment result",
                        "shown text", "corrected text", "reference"])
            w.writerows(edit_rows)
        with open(out / f"{name}-segments.csv", "w", newline="") as fh:
            w = csv.writer(fh)
            w.writerow(["segment", "reference words", "errors before", "errors after", "change", "edits applied"])
            w.writerows(seg_rows)
        print(f"{name}: {len(rows)} segments; cached words differ from raw phone text in {mismatch_words}, "
              f"cached reference differs in {mismatch_ref}; edits {len(edit_rows)}, edits that bring no guess closer {not_in_hyp}; "
              f"independent scoring {100*tot_before/tot_ref:.3f}% -> {100*tot_after/tot_ref:.3f}%, "
              f"net {tot_after - tot_before:+d}, better {better}, worse {worse}")


if __name__ == "__main__":
    main()
