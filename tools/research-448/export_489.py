"""#489: export the re-measured #481 correction model for the app, and a parity fixture for the Kotlin port.

Writes, with CORR_TAG=-lead-p1 and CORR_PRUNE=1 (the frozen configuration retrained on the run with silence first):
  <out>/trees.tsv.gz       the baseline, threshold and feature names, then each tree's nodes as rows
  <out>/trigram.tsv.gz     the pruned AMI trigram's counts, one "w1 w2 w3<TAB>count" per line
  <fixture>                for every EdAcc development message: its input and Python's candidates, features and probabilities,
                           as tab-separated records (S us gb for the spelling entries the messages use, then M text, H score text, K level start end, T tokens, C start end words features p)

Usage: export_489.py <out dir> <fixture path>
"""
import gzip
import json
import pickle
import sys
from pathlib import Path

import corr
import grammar_score as gs
from common import FILLERS, fold
from dataset import load


def main(out, fixture):
    out.mkdir(parents=True, exist_ok=True)
    m, names, threshold = pickle.load(open(corr.OUT / f"model-final{corr.TAG}.pkl", "rb"))
    with gzip.open(out / "trees.tsv.gz", "wt", encoding="utf-8") as f:
        f.write(f"baseline\t{float(m._baseline_prediction.ravel()[0])!r}\n")
        f.write(f"threshold\t{threshold!r}\n")
        f.write("features\t" + ",".join(names) + "\n")
        for (t,) in m._predictors:
            n = t.nodes
            f.write(f"tree\t{len(n)}\n")
            for row in n:
                f.write(f"{int(row['feature_idx'])}\t{float(row['num_threshold'])!r}\t{int(row['left'])}\t{int(row['right'])}\t"
                        f"{int(row['is_leaf'])}\t{float(row['value'])!r}\n")
    featurer = corr.Featurer.__new__(corr.Featurer)
    featurer.ami = corr.ami_lm()
    featurer.freq = __import__("collections").Counter({k[0]: v for k, v in featurer.ami.c1.items()})
    with gzip.open(out / "trigram.tsv.gz", "wt", encoding="utf-8") as f:
        for k in sorted(featurer.ami.c3):
            f.write(f"{' '.join(k)}\t{featurer.ami.c3[k]}\n")
    rows = [r for r in load() if r["set"] == "edacc" and r["part"] == "dev"]
    cols = names
    texts = [t for r in rows for msg in r["messages"] for t in [msg["text"]] + [h["text"] for h in msg.get("hypotheses", [])]]
    used = sorted({p for t in texts for m in gs.TOKEN.finditer(fold(t).lower().replace("\u2019", "'"))
                   for p in raw_parts(m.group()) if gs.SPELLING.get(p, p) != p})
    with gzip.open(fixture, "wt", encoding="utf-8") as f:
        for w in used:
            f.write(f"S\t{w}\t{gs.SPELLING[w]}\n")
        for r in rows:
            for msg in r["messages"]:
                toks, words, shown_score, cands, level, ctx = corr.message_candidates(
                    msg["text"], msg.get("hypotheses", []), msg.get("marks", {}), {})
                nh = len(msg.get("hypotheses", []))
                f.write(f"M\t{msg['text']}\n")
                for h in msg.get("hypotheses", []):
                    f.write(f"H\t{float(h['score'])!r}\t{h['text']}\n")
                for name, ms in msg.get("marks", {}).items():
                    for mk in ms:
                        f.write(f"K\t{name}\t{mk['start']}\t{mk['end']}\n")
                f.write("T\t" + " ".join(words) + "\n")
                for key, c in cands.items():
                    if all(w in FILLERS for w in words[key[0]:key[1]] + list(key[2])):
                        continue
                    fe = lean_features(featurer, words, level, shown_score, nh, key, c, ctx)
                    p = float(m.predict_proba([[fe[n] for n in cols]])[0, 1])
                    f.write(f"C\t{key[0]}\t{key[1]}\t{' '.join(key[2])}\t" + ",".join(repr(float(fe[n])) for n in cols)
                            + f"\t{p!r}\n")


def raw_parts(word):
    """grammar_score.norm before the spelling table."""
    w = word.lstrip("'")
    if w.endswith("'") and not w.endswith("s'"):
        w = w.rstrip("'")
    if not w:
        return []
    w = gs.SAME.get(w, w)
    return gs.CONTRACTIONS.get(w, w).split()


def lean_features(featurer, words, level, shown_score, nh, key, c, ctx):
    """corr.Featurer.features without the LibriSpeech, sound and tag features, which the frozen model does not use."""
    import math
    i1, i2, rep = key
    rep = list(rep)
    old = words[i1:i2]
    new = words[:i1] + rep + words[i2:]
    lo, hi = max(i1 - 2, 0), i1 + len(rep) + 3
    lo_old, hi_old = max(i1 - 2, 0), i2 + 3
    lm = lambda seq, a, b: corr.Featurer.lm(featurer, featurer.ami, seq, a, b)
    f = {
        "hyps": c["hyps"], "hyp_share": c["hyps"] / max(nh, 1), "rank": c["rank"],
        "score_gap": (c["best"] - shown_score) if c["hyps"] else -50.0, "from_hyps": int(c["hyps"] > 0),
        "n_old": len(old), "n_new": len(rep), "sub": int(bool(old) and bool(rep)), "ins": int(not old), "dele": int(not rep),
        "mark_max": max(level[i1:i2], default=0), "mark_near": max(level[max(i1 - 1, 0):i2 + 1], default=0),
        "filler_old": sum(w in FILLERS for w in old), "filler_new": sum(w in FILLERS for w in rep),
        "repeat_old": int(bool(old) and (words[i1 - 1:i1] == old[:1] or words[i2:i2 + 1] == old[-1:])),
        "repeat_new": int(bool(rep) and (words[i1 - 1:i1] == rep[:1] or words[i2:i2 + 1] == rep[-1:])),
        "ami_old": lm(words, lo_old, hi_old), "ami_new": lm(new, lo, hi),
        "freq_old": min((math.log1p(featurer.freq.get(w, 0)) for w in old), default=-1),
        "freq_new": min((math.log1p(featurer.freq.get(w, 0)) for w in rep), default=-1),
        "pos": i1 / max(len(words), 1), "at_start": int(i1 == 0), "at_end": int(i2 >= len(words)), "length": len(words),
    }
    f["ami_gain"] = f["ami_new"] - f["ami_old"]
    f["disputed"] = max(ctx["touched"][i1:max(i2, i1 + 1)]) / max(nh, 1)
    f["top_gap"], f["spread"], f["shown_is_top"] = ctx["top_gap"], ctx["spread"], ctx["shown_is_top"]
    f["edge_ins"] = int(i1 == i2 and (i1 == 0 or i1 >= len(words)))
    f["n_hyps"] = nh
    return f


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]))
