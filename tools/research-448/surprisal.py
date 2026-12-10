"""Spike #448, approach E (exploratory): a language model's surprisal as a marking signal.

For each shown message, every word gets the model's log probability given the words before it (the sum over its
tokens). A word is marked when that is below a threshold t, optionally only when the engine's hypotheses also disagree
there or the word is unknown. Precision and recall over aligned words are compared with the shipped levels.

Usage: surprisal.py score MODEL ROWS ; surprisal.py eval MODEL ROWS     ROWS: screen | dev | final
"""
import json
import sys
import time

import jiwer
import numpy as np

from common import WORK, words
from rescore import cased, prefix, rows_for

OUT = WORK / "surprisal"


def word_logprobs(model, text):
    """Log probability of each word of text (as shown), given the words before it."""
    pre = model.tokenize("\n", special=True)
    pieces = text.split()
    toks, owner = [], []
    for i, w in enumerate(pieces):
        t = model.tokenize((" " if i else "") + w)
        toks += t
        owner += [i] * len(t)
    whole = model.tokenize(text)
    lps = model.logprobs(pre + toks, len(pre))
    per = [0.0] * len(pieces)
    for o, lp in zip(owner, lps):
        per[o] += lp
    return per, whole == toks


def score(model_name, which):
    from fastlm import Model

    rows = rows_for(which)
    OUT.mkdir(exist_ok=True)
    path = OUT / f"{which}-{model_name}.jsonl"
    done = {json.loads(l)["clip"] for l in open(path)} if path.exists() else set()
    t0 = time.time()
    n_split = 0
    with Model(model_name) as m, open(path, "a") as fh:
        for r in rows:
            if r["clip"] in done:
                continue
            msgs = []
            for msg in r["messages"]:
                per, same = word_logprobs(m, msg["text"])
                n_split += not same
                msgs.append(per)
            fh.write(json.dumps({"clip": r["clip"], "words": msgs}) + "\n")
    print(f"{model_name} {which}: {time.time() - t0:.0f}s, {n_split} messages tokenised differently word by word", flush=True)


def labels(r):
    """For each shown word (split on spaces), whether it is wrong against the reference, via normalised alignment."""
    out = []
    ref = words(r["ref"])
    for msg in r["messages"]:
        pieces = msg["text"].split()
        norm, owner = [], []
        for i, w in enumerate(pieces):
            ws = words(w)
            norm += ws
            owner += [i] * len(ws)
        wrong = [False] * len(pieces)
        if norm and ref:
            for ch in jiwer.process_words(" ".join(ref), " ".join(norm)).alignments[0]:
                if ch.type in ("substitute", "insert"):
                    for j in range(ch.hyp_start_idx, ch.hyp_end_idx):
                        wrong[owner[j]] = True
        elif norm:
            wrong = [True] * len(pieces)
        out.append(wrong)
    return out


def shipped_marks(msg, level):
    """Word indices (split on spaces) the app marked at a level."""
    pieces = msg["text"].split()
    spans, pos = [], 0
    for w in pieces:
        s = msg["text"].index(w, pos)
        spans.append((s, s + len(w)))
        pos = s + len(w)
    marked = set()
    for mk in msg["marks"][level]:
        for i, (a, b) in enumerate(spans):
            if a < mk["end"] and b > mk["start"]:
                marked.add(i)
    return marked


def evaluate(model_name, which, thresholds=(-6, -8, -10, -12, -14, -16, -18, -20)):
    rows = {r["clip"]: r for r in rows_for(which)}
    sc = {d["clip"]: d["words"] for d in map(json.loads, open(OUT / f"{which}-{model_name}.jsonl"))}
    items = []
    for clip, per in sc.items():
        r = rows[clip]
        for msg, lps, wrong in zip(r["messages"], per, labels(r)):
            unk = shipped_marks(msg, "UnknownWords")
            tight = shipped_marks(msg, "Tight")
            medium = shipped_marks(msg, "Medium")
            for i, (lp, w) in enumerate(zip(lps, wrong)):
                items.append((lp, w, i in unk, i in tight, i in medium))
    lp = np.array([x[0] for x in items])
    wrong = np.array([x[1] for x in items])
    unk, tight, medium = (np.array([x[k] for x in items]) for k in (2, 3, 4))

    def pr(mask):
        m = int(mask.sum())
        hit = int((mask & wrong).sum())
        return {"marked": m, "precision": hit / m if m else float("nan"), "recall": hit / int(wrong.sum()),
                "correct_marked": float((mask & ~wrong).sum() / (~wrong).sum())}

    out = {"model": model_name, "rows": which, "words": len(items), "wrong": int(wrong.sum()),
           "shipped": {"UnknownWords": pr(unk), "Tight": pr(tight), "Medium": pr(medium)}, "surprisal": {}, "tight_or_surprisal": {}}
    for t in thresholds:
        out["surprisal"][t] = pr(lp < t)
        out["tight_or_surprisal"][t] = pr(tight | (lp < t))
    return out


if __name__ == "__main__":
    cmd, model, which = sys.argv[1:4]
    if cmd == "score":
        score(model, which)
    else:
        print(json.dumps(evaluate(model, which), indent=1))
