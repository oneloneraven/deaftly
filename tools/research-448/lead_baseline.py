"""Spike #487: shown-text errors and first-word recovery, earlier phone run (-p1 caches) against the run with 0.5 s of
silence first (-lead-p1 caches). Development and training data only; EdAcc validation and VCTK stay held out."""
import pickle
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parent / "work/481"
for name in ("edacc_train", "edacc_dev", "ami"):
    cells = []
    for tag in ("-p1", "-lead-p1"):
        segs = pickle.load(open(OUT / f"cands-{name}{tag}.pkl", "rb"))
        refw = sum(len(s["ref"]) for s in segs)
        err = sum(s["errors"] for s in segs)
        first = sum(bool(s["ref"]) and s["words"][:1] == s["ref"][:1] for s in segs)
        last = sum(bool(s["ref"]) and s["words"][-1:] == s["ref"][-1:] for s in segs)
        cells.append((tag, len(segs), refw, err, first, last, {s["clip"]: s["errors"] for s in segs}))
    (_, n, refw, e0, f0, l0, a), (_, _, _, e1, f1, l1, b) = cells
    better = sum(b[k] < a[k] for k in a)
    worse = sum(b[k] > a[k] for k in a)
    print(f"{name}: {n} segments, {refw} reference words; errors {e0} ({100 * e0 / refw:.2f}%) -> {e1} ({100 * e1 / refw:.2f}%), "
          f"segments better {better}, worse {worse}; first word right {f0} -> {f1}; last word right {l0} -> {l1}", flush=True)
