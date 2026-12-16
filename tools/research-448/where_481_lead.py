"""Spike #487: where #481's applied held-out edits fall, on the run with silence first (reported after scoring)."""
import collections
import pickle

from corr import OUT, TAG, apply, cached, choose, errors, matrix, split_scores

m, cols_names, t = pickle.load(open(OUT / f"model-final{TAG}.pkl", "rb"))
segs = cached("edacc_val")
names, X, _ = matrix(segs)
idx = [names.index(n) for n in cols_names]
per = split_scores(segs, m.predict_proba(X[:, idx])[:, 1])
kind = collections.defaultdict(lambda: [0, 0, 0, 0])
words = collections.Counter()
for s, sc in zip(segs, per):
    for a, b, rep in choose(s, sc, t):
        d = errors(s["ref"], apply(s["words"], [(a, b, rep)])) - s["errors"]
        op = "insert" if a == b else "delete" if not rep else "substitute"
        pos = "start" if a == 0 else "end" if b == len(s["words"]) else "inside"
        k = kind[f"{op} at {pos}"]
        k[0 if d < 0 else 1 if d > 0 else 2] += 1
        k[3] += d
        if op == "insert":
            words[" ".join(rep)] += 1
for k, (h, w, n, net) in sorted(kind.items(), key=lambda x: x[1][3]):
    print(f"{k}: helpful {h}, harmful {w}, neutral {n}, net {net:+d}")
print("most common insertions:", ", ".join(f"{w} {c}" for w, c in words.most_common(10)))
