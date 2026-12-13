"""Spike #481, after held-out scoring: threshold curve and applied edit types on held-out data. Reporting only."""
import sys, json, pickle, collections
sys.path.insert(0, ".")
import corr
m, names, t = pickle.load(open(corr.OUT / "model-final-p1.pkl", "rb"))
out = {}
for name in ("edacc_val", "vctk"):
    segs = corr.cached(name)
    every, X, _ = corr.matrix(segs)
    X = X[:, [every.index(n) for n in names]]
    sc = corr.split_scores(segs, m.predict_proba(X)[:, 1])
    curve = []
    for tt in (0.45, 0.5, 0.55, 0.6, 0.625, 0.65, 0.675, 0.7, 0.75, 0.8):
        r = corr.evaluate(segs, sc, tt); lo, hi = corr.interval(r["per_seg"])
        curve.append({"threshold": tt, "net": r["net"], "interval": [lo, hi], "better": r["better"], "worse": r["worse"],
                      "worse_share": r["worse_share"], "rate_after": r["rate_after"], "applied": r["applied"]})
        print(name, curve[-1], flush=True)
    kinds = collections.defaultdict(lambda: [0, 0, 0])
    for s, ss in zip(segs, sc):
        for a, b, rep in corr.choose(s, ss, t):
            c = next(c for c in s["cands"] if c["edit"] == (a, b, rep))
            k = ("insert" if a == b else "delete" if not rep else "substitute") + (" at edge" if c["f"]["at_start"] or c["f"]["at_end"] else " inside")
            kinds[k][0 if c["delta"] < 0 else 1 if c["delta"] > 0 else 2] += 1
    print(name, dict(kinds))
    msgs = collections.Counter(s["clip"] for s in segs)
    out[name] = {"curve": curve, "applied_by_kind_helpful_harmful_neutral": dict(kinds)}
json.dump(out, open(corr.OUT / "post-scoring.json", "w"), indent=1)
