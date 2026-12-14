"""Spike #481, after held-out scoring: held-out net with discourse words removed and repeats collapsed. Reporting only."""
import sys, pickle, collections
sys.path.insert(0, ".")
import corr
from common import FILLERS
DISC = set(FILLERS) | {"yeah", "yes", "yep", "no", "well", "oh", "so", "and", "but", "like", "okay", "ok", "right", "mm", "hmm", "ah", "eh", "oh", "now", "actually", "just", "you", "know"}
DISC -= {"no", "you", "know", "just", "now", "actually"}
def clean(ws):
    ws = [w for w in ws if w not in DISC]
    return [w for i, w in enumerate(ws) if i == 0 or w != ws[i - 1]]
m, names, t = pickle.load(open(corr.OUT / "model-final-p1.pkl", "rb"))
for name in ("edacc_val",):
    segs = corr.cached(name)
    every, X, _ = corr.matrix(segs)
    X = X[:, [every.index(n) for n in names]]
    sc = corr.split_scores(segs, m.predict_proba(X)[:, 1])
    for tt in (0.6, 0.675, 0.7):
        net = b = w = 0; words = 0; base = 0; ins = collections.Counter()
        for s, ss in zip(segs, sc):
            words += len(clean(s["ref"])); e0 = corr.errors(clean(s["ref"]), clean(s["words"])); base += e0
            taken = corr.choose(s, ss, tt)
            if not taken: continue
            if tt == 0.675:
                for a, bb, rep in taken: ins[" ".join(rep) or "(delete)"] += 1
            d = corr.errors(clean(s["ref"]), clean(corr.apply(s["words"], taken))) - e0
            net += d; b += d < 0; w += d > 0
        print(f"{name} t={tt} clean scoring: rate {100*base/words:.3f}% net {net:+d} better {b} worse {w}")
        if tt == 0.675:
            print(ins.most_common(25))
