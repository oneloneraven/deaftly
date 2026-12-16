"""Spike #487: spike #481's frozen settings, retrained on the run with 0.5 s of silence first, scored on development."""
import json

from corr import OUT, cached, cv_threshold, evaluate, interval, keep_fn, matrix, split_scores, tree_model

frozen = json.load(open(OUT / "frozen.json"))
train = [s for n in frozen["train"] for s in cached(n)]
names, X, y = matrix(train)
keep = keep_fn(frozen["features"])
cols = [i for i, n in enumerate(names) if keep(n)]
t = cv_threshold(train, cols, frozen["params"], frozen.get("threshold_from"))
m = tree_model(frozen["params"]).fit(X[:, cols], y)
dev = cached("edacc_dev")
_, Xd, _ = matrix(dev)
for th in sorted({t, 0.5, 0.6, 0.675, 0.7}):
    r = evaluate(dev, split_scores(dev, m.predict_proba(Xd[:, cols])[:, 1]), th)
    lo, hi = interval(r["per_seg"])
    print(f"{'chosen ' if th == t else ''}threshold {th}: {r['rate_before']:.3f}% -> {r['rate_after']:.3f}%, net {r['net']:+d} "
          f"({lo:+.0f} to {hi:+.0f}), better {r['better']}, worse {r['worse']} ({r['worse_share']:.2f}%), applied {r['applied']}", flush=True)
