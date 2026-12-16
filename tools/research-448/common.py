"""Spike #448: shared scoring. Every result script imports this, so references and outputs are treated identically.

The rules are the test strategy's (vault: deaftly/plans/2026-12-10-transcription-test-strategy.md).
"""
import json
import os
import re
import unicodedata
from pathlib import Path

import jiwer
import numpy as np

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
WORK = HERE / "work"
WORDLISTS = ROOT / "app/build/generated/wordLists/wordlist"
SCOWL = ROOT / "tools/llm-spike/scowl/scowl-2020.12.07/final"
SEED = 448

FILLERS = {"um", "uh", "ah", "er", "erm", "hmm", "mm", "mhm", "eh", "uhm", "hm"}
SAME = {"ok": "okay", "alright": "all right"}
CONTRACTIONS = {
    "there'll": "there will", "i'm": "i am", "it's": "it is", "don't": "do not", "we're": "we are", "they're": "they are",
    "can't": "cannot", "won't": "will not", "isn't": "is not", "that's": "that is", "we'll": "we will", "i'll": "i will",
    "you're": "you are", "didn't": "did not", "doesn't": "does not", "wasn't": "was not", "i've": "i have", "we've": "we have",
    "couldn't": "could not", "wouldn't": "would not", "aren't": "are not", "there's": "there is", "let's": "let us",
    "he's": "he is", "she's": "she is", "what's": "what is", "haven't": "have not", "shouldn't": "should not",
    "you've": "you have", "they've": "they have", "you'll": "you will", "they'll": "they will", "he'll": "he will",
    "she'll": "she will", "i'd": "i would", "you'd": "you would", "he'd": "he would", "she'd": "she would",
    "we'd": "we would", "they'd": "they would", "weren't": "were not", "hasn't": "has not", "hadn't": "had not",
    "who's": "who is", "where's": "where is", "how's": "how is", "here's": "here is", "y'all": "you all",
    "gonna": "going to", "wanna": "want to", "gotta": "got to", "cos": "because", "'cause": "because",
}


def _spelling():
    table = {}
    for line in (WORDLISTS / "british-spelling.tsv").read_text().splitlines():
        us, gb = line.split("\t")
        table[us] = gb
    return table


SPELLING = _spelling()


def fold(text):
    return "".join(c for c in unicodedata.normalize("NFKD", text) if not unicodedata.combining(c))


def words(text):
    """Normalised word list: tags, fillers and punctuation removed, contractions expanded, one spelling."""
    t = fold(text).lower().replace("’", "'")
    t = re.sub(r"<[^>]*>", " ", t)
    t = re.sub(r"[^a-z0-9' ]+", " ", t)
    out = []
    for w in t.split():
        w = w.strip("'")
        if not w or w in FILLERS:
            continue
        w = SAME.get(w, w)
        w = CONTRACTIONS.get(w, w)
        for part in w.split():
            out.append(SPELLING.get(part, part))
    return out


def _levels():
    levels = {}
    for line in (WORDLISTS / "british-words.tsv").read_text().splitlines():
        w, lvl = line.split("\t")
        levels[w] = int(lvl)
    return levels


LEVELS = _levels()


def _proper_only():
    proper, common = set(), set()
    for f in SCOWL.iterdir():
        m = re.match(r"(english|british|british_variant_1)-(words|contractions|proper-names|upper)\.(\d+)$", f.name)
        if not m:
            continue
        target = proper if m.group(2) == "proper-names" else common
        for w in f.read_text(encoding="latin-1").split("\n"):
            w = w.strip().lower()
            if w:
                target.add(w)
    return proper - common


PROPER_ONLY = _proper_only()


def _class_levels():
    """Lowest SCOWL level of each word across the en_GB lists, abbreviations included (the shipped list leaves them out)."""
    levels = {}
    for f in SCOWL.iterdir():
        m = re.match(r"(english|british|british_variant_1)-(words|contractions|upper|abbreviations)\.(\d+)$", f.name)
        if not m:
            continue
        for w in f.read_text(encoding="latin-1").split("\n"):
            w = w.strip().lower()
            if w:
                levels[w] = min(levels.get(w, 99), int(m.group(3)))
    return levels


CLASS_LEVELS = _class_levels()
EVERYDAY_LEVEL = 50


def word_class(word):
    """everyday, rare or unlisted, per the strategy."""
    level = CLASS_LEVELS.get(word)
    if level is None:
        if word.isdigit():
            return "everyday"
        return "rare" if word in PROPER_ONLY else "unlisted"
    if level <= EVERYDAY_LEVEL and word not in PROPER_ONLY:
        return "everyday"
    return "rare"


def counts(ref, hyp):
    """Per-message error counts. ref and hyp are normalised word lists."""
    c = {"ref": len(ref), "sub": 0, "del": 0, "ins": 0, "everyday": 0, "everyday_err": 0,
         "rare": 0, "rare_ok": 0, "unlisted": 0, "unlisted_ok": 0, "exact": int(ref == hyp)}
    classes = [word_class(w) for w in ref]
    for k in classes:
        c[k] += 1
    if not ref and not hyp:
        return c
    if not ref:
        c["ins"] = len(hyp)
        return c
    if not hyp:
        c["del"] = len(ref)
        c["everyday_err"] = classes.count("everyday")
        return c
    out = jiwer.process_words(" ".join(ref), " ".join(hyp))
    for chunk in out.alignments[0]:
        span = range(chunk.ref_start_idx, chunk.ref_end_idx)
        if chunk.type == "insert":
            c["ins"] += chunk.hyp_end_idx - chunk.hyp_start_idx
            continue
        if chunk.type == "equal":
            for i in span:
                if classes[i] in ("rare", "unlisted"):
                    c[classes[i] + "_ok"] += 1
            continue
        c["sub" if chunk.type == "substitute" else "del"] += len(span)
        c["everyday_err"] += sum(1 for i in span if classes[i] == "everyday")
    return c


def summary(rows):
    """Totals over per-message count dicts."""
    t = {k: sum(r[k] for r in rows) for k in rows[0]} if rows else {}
    t["n"] = len(rows)
    t["wer"] = (t["sub"] + t["del"] + t["ins"]) / max(t["ref"], 1)
    t["everyday_wer"] = (t["everyday_err"] + t["ins"]) / max(t["everyday"], 1)
    t["sentence_err"] = 1 - t["exact"] / max(t["n"], 1)
    t["rare_recall"] = t["rare_ok"] / t["rare"] if t["rare"] else float("nan")
    t["unlisted_recall"] = t["unlisted_ok"] / t["unlisted"] if t["unlisted"] else float("nan")
    return t


def cluster_bootstrap(rows, clusters, stat, n=10_000, seed=SEED):
    """95% interval of stat(rows) resampling whole clusters. rows and clusters are parallel lists."""
    groups = {}
    for r, k in zip(rows, clusters):
        groups.setdefault(k, []).append(r)
    keys = sorted(groups)
    rng = np.random.default_rng(seed)
    values = []
    for _ in range(n):
        pick = rng.integers(0, len(keys), len(keys))
        sample = [r for i in pick for r in groups[keys[i]]]
        values.append(stat(sample))
    lo, hi = np.percentile(values, [2.5, 97.5])
    return float(lo), float(hi)


def sign_test(better, worse):
    """Exact two-sided sign test p-value."""
    from math import comb

    n = better + worse
    if n == 0:
        return 1.0
    k = min(better, worse)
    p = sum(comb(n, i) for i in range(0, k + 1)) / 2 ** n
    return min(1.0, 2 * p)


def load_meta():
    return {m["clip"]: m for m in map(json.loads, open(WORK / "corpus/meta.jsonl"))}


# CORR_RUN=lead reads spike #487's phone run, which put 0.5 s of silence before each clip, in place of the earlier run.
LEAD_RESULTS = {
    "edacc-results.jsonl": "487/results/lead-edacc.jsonl",
    "edaccval-results.jsonl": "487/results/lead-edacc-val.jsonl",
    "vctk-results.jsonl": "487/results/lead-vctk.jsonl",
    "481/ami-results.jsonl": "487/results/lead-ami.jsonl",
}


def results_path(name):
    return WORK / (LEAD_RESULTS[name] if os.environ.get("CORR_RUN") == "lead" else name)


def load_phone(name):
    return [json.loads(line) for line in open(results_path(name)) if line.strip()]


def conversation(meta):
    """EdAcc speakers are EDACC-C08-A and -B; both sides of a call form one cluster. VCTK clusters by speaker."""
    if meta["set"] == "edacc":
        return meta["speaker"].rsplit("-", 1)[0]
    return meta["speaker"]
