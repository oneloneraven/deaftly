"""Spike #481: compare training sets on development with honest thresholds (shippable configuration)."""
import sys
sys.path.insert(0, ".")
import corr, ablate
from sklearn.ensemble import HistGradientBoostingClassifier
P = dict(max_iter=200, early_stopping=False, learning_rate=0.05, max_leaf_nodes=15, min_samples_leaf=40,
         l2_regularization=1.0, random_state=481)
corr.model = lambda kind: HistGradientBoostingClassifier(**P)
keep = corr.keep_fn({"plus": ["lm_ami"]})
dev = corr.cached("edacc_dev")
for tr in (["edacc_train"], ["ami"], ["edacc_train", "ami"]):
    train = [s for n in tr for s in corr.cached(n)]
    r, _, _ = ablate.honest(train, dev, keep)
    print("+".join(tr), r["threshold"], r["net"], [round(x) for x in r["interval"]], r["better"], r["worse"], flush=True)
