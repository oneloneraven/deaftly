"""Spike #481: feature-group ablation with the threshold chosen by 5-fold cross-validation on the training sets."""
import json
import sys

import numpy as np

import corr

GROUPS = {
    "lm_ami": lambda n: n.startswith("ami_"),
    "lm_libri": lambda n: n.startswith("libri_"),
    "sound": lambda n: n == "sound",
    "tags": lambda n: n.split("_")[0] in ("prev", "old", "next", "new"),
    "grammar": lambda n: n.startswith("rule_"),
}


def honest(train, dev, keep, kind="trees"):
    names, X, y = corr.matrix(train)
    cols = [i for i, n in enumerate(names) if keep(n)]
    X = X[:, cols]
    groups = sorted({s["cluster"] for s in train})
    fold = {g: i % 5 for i, g in enumerate(groups)}
    segfold = np.array([fold[s["cluster"]] for s in train for _ in s["cands"]])
    oof = np.zeros(len(y))
    for k in range(5):
        m = corr.model(kind).fit(X[segfold != k], y[segfold != k])
        oof[segfold == k] = m.predict_proba(X[segfold == k])[:, 1]
    res = []
    for t in corr.THRESHOLDS:
        r = corr.evaluate(train, corr.split_scores(train, oof), t)
        r["threshold"] = t
        res.append(r)
    t = corr.pick_threshold(res)["threshold"]
    m = corr.model(kind).fit(X, y)
    _, Xd, _ = corr.matrix(dev)
    r = corr.evaluate(dev, corr.split_scores(dev, m.predict_proba(Xd[:, cols])[:, 1]), t)
    lo, hi = corr.interval(r["per_seg"])
    return {"threshold": t, "features": len(cols), "net": r["net"], "interval": [lo, hi], "better": r["better"],
            "worse": r["worse"], "worse_share": r["worse_share"], "rate_before": r["rate_before"],
            "rate_after": r["rate_after"], "applied": r["applied"]}, m, [names[i] for i in cols]


def main(train_names):
    train = [s for n in train_names for s in corr.cached(n)]
    dev = corr.cached("edacc_dev")
    out = {}
    variants = {"all": lambda n: True,
                "lean": lambda n: not any(g(n) for g in GROUPS.values())}
    for g, f in GROUPS.items():
        variants[f"all minus {g}"] = (lambda f: lambda n: not f(n))(f)
        variants[f"lean plus {g}"] = (lambda f: lambda n: f(n) or not any(h(n) for h in GROUPS.values()))(f)
    for name, keep in variants.items():
        r, _, _ = honest(train, dev, keep)
        out[name] = r
        print(f"{name:22s} features {r['features']:3d} threshold {r['threshold']} net {r['net']:+4d} "
              f"({r['interval'][0]:+.0f} to {r['interval'][1]:+.0f}) better {r['better']} worse {r['worse']}", flush=True)
    json.dump(out, open(corr.OUT / f"ablate-{'+'.join(train_names)}.json", "w"), indent=1)


if __name__ == "__main__":
    main(sys.argv[1:] or ["edacc_train"])
