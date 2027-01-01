"""The corrected-run figures in the article "Part II: Squiggle Whack-a-mole" (deaftly.com). Plan: docs/spikes/715-article-part-two.

Usage:
  article_part2.py export SET OUT      write a phone run (val or vctk) as the TSV that ReplayTest.kt reads
  article_part2.py marking             score the replays in raw/replay-SET.tsv.gz; writes raw/marking.json
  article_part2.py lm MODEL            score every hypothesis with a model (trigram or a file in work/models); cached in work/
  article_part2.py check MODEL         compare that scoring with #448's, a few messages at a time
  article_part2.py tune NAME           choose settings on the tuning clips: engine, trigram, base, instruct, G, K-T or K-M
  article_part2.py final               score the chosen settings once on the held-out sets; writes raw/rescoring.json
"""
import collections
import contextlib
import gzip
import json
import random
import re
import sys
import time

import jiwer
import numpy as np

import harm
import rescore
from article_part1 import CORRECTIONS, FIRST, ROOT, lines, paired, rate, rows_of, shown
from article_part1 import RAW as RUN
from common import SEED, WORK, conversation, counts, words

RAW = ROOT / "docs/spikes/715-article-part-two/raw"
CACHE = WORK / "715"
LEVELS = ("UnknownWords", "Tight", "Medium")
MODELS = {"trigram": "trigram", "base": "SmolLM2-135M.Q8_0.gguf", "instruct": "SmolLM2-135M-Instruct-Q8_0.gguf"}
VARIANTS = ("G", "K-T", "K-M")


def held_out(name):
    if name == "vctk":
        rows = rows_of(FIRST / "meta.jsonl.gz", RUN / "lead-vctk.jsonl.gz")
    else:
        rows = rows_of(RUN / "meta-edacc-val.jsonl.gz", RUN / "lead-edacc-val.jsonl.gz")
    text = {r["clip"]: shown(r).lower() for r in rows}
    cluster = {r["clip"]: r["cluster"] for r in rows}
    for r in rows:
        stem, n = r["clip"].rsplit("-", 1)
        before = f"{stem}-{int(n) - 1}" if name == "val" else None
        r["context"] = text[before] if before in text and cluster[before] == r["cluster"] else ""
    return rows


def tuning():
    """#448's 1,000 tuning clips: #487's phone results, with the desktop transcript #448 used as the previous message."""
    split = json.loads((FIRST / "split.json").read_text())
    rows = rows_of(FIRST / "meta.jsonl.gz", RUN / "lead-edacc-dev.jsonl.gz", RUN / "lead-edacc-train.jsonl.gz")
    dev = sorted(m["clip"] for m in lines(FIRST / "meta.jsonl.gz")
                 if m["set"] == "edacc" and split[conversation(m)] == "dev")
    random.Random(SEED).shuffle(dev)
    chosen = set(dev[:1000])
    context = json.loads((RAW / "tuning-context.json").read_text())
    return [{**r, "context": context[r["clip"]]} for r in rows if r["clip"] in chosen]


# Marking

INITIALISM = re.compile(r"[A-Z]{2,}(?:'?s)?")


def scored_words(word, ref):
    """The app joins spelled-out initialisms; take them apart again where the reference spells them out."""
    if INITIALISM.fullmatch(word) and word.lower() not in ref:
        return list(re.match("[A-Z]+", word).group().lower())
    return words(word)


def replayed(name):
    rows = {r["clip"]: {**r, "out": []} for r in held_out(name)}
    with gzip.open(RAW / f"replay-{name}.tsv.gz", "rt") as f:
        for line in f:
            clip, _, text, *marks = line.rstrip("\n").split("\t")
            parsed = [[(int(a), int(b), c.split("|") if c else []) for a, b, c in (m.split(",", 2) for m in level.split(";") if m)]
                      for level in marks]
            rows[clip]["out"].append((text, dict(zip(LEVELS, parsed))))
    return list(rows.values())


def mark_counts(row):
    ref = words(row["ref"])
    known = set(ref)
    shown_words, marks = [], {level: [] for level in LEVELS}
    for text, levels in row["out"]:
        spans = []
        for m in re.finditer(r"\S+", text):
            at = len(shown_words)
            shown_words += scored_words(m.group(), known)
            spans.append((m.start(), m.end(), range(at, len(shown_words))))
        for level, found in levels.items():
            marks[level] += [({i for a, b, at in spans if a < end and b > start for i in at}, alts) for start, end, alts in found]
    truth = {}
    if ref and shown_words:
        for c in jiwer.process_words(" ".join(ref), " ".join(shown_words)).alignments[0]:
            if c.type in ("substitute", "insert"):
                for k, j in enumerate(range(c.hyp_start_idx, c.hyp_end_idx)):
                    truth[j] = ref[c.ref_start_idx + k] if c.type == "substitute" else None
    else:
        truth = dict.fromkeys(range(len(shown_words)))
    out = {}
    for level in LEVELS:
        c = collections.Counter(words=len(shown_words), wrong=len(truth), right=len(shown_words) - len(truth))
        marked = set()
        for at, alts in marks[level]:
            marked |= at
            c["marks"] += 1
            c["marks_on_wrong"] += bool(at & truth.keys())
            if len(at) == 1 and truth.get(*at):
                offered = [words(a) for a in alts[:3]]
                c["one_word"] += 1
                c["first"] += offered[:1] == [[truth[min(at)]]]
                c["any"] += [truth[min(at)]] in offered
        c["wrong_marked"], c["right_marked"] = len(marked & truth.keys()), len(marked - truth.keys())
        out[level] = c
    return out


RATIOS = {"wrong_words_marked": ("wrong_marked", "wrong"), "right_words_marked": ("right_marked", "right"),
          "marks_on_wrong_words": ("marks_on_wrong", "marks"), "first_suggestion_right": ("first", "one_word"),
          "any_suggestion_right": ("any", "one_word")}


def ratios(rows, level):
    clusters = sorted({r["cluster"] for r in rows})
    total = {k: collections.Counter() for k in clusters}
    for r in rows:
        total[r["cluster"]].update(r["counts"][level])
    rng = np.random.default_rng(SEED)
    picks = rng.integers(0, len(clusters), (10_000, len(clusters)))
    out = {"counts": dict(sum(total.values(), collections.Counter()))}
    for name, (top, bottom) in RATIOS.items():
        t, b = (np.array([total[k][x] for k in clusters], float) for x in (top, bottom))
        low, high = np.percentile(t[picks].sum(1) / np.maximum(b[picks].sum(1), 1), [2.5, 97.5])
        out[name] = {"value": t.sum() / max(b.sum(), 1), "low": low, "high": high}
    return out


def marking():
    out = {}
    for name in ("vctk", "val"):
        rows = replayed(name)
        for r in rows:
            r["counts"] = mark_counts(r)
        out[name] = {level: ratios(rows, level) for level in LEVELS}
        took = np.array([m["mark_us"] for r in rows for m in r["messages"]]) / 1000
        out[name]["phone_marking_ms"] = {"messages": len(took), "median": float(np.median(took)),
                                         "p95": float(np.percentile(took, 95)), "max": float(took.max())}
    (RAW / "marking.json").write_text(json.dumps(out, indent=1))
    for name, levels in out.items():
        print(name, levels["phone_marking_ms"])
        for level in LEVELS:
            print(" ", level, {k: f"{100 * v['value']:.1f}% ({100 * v['low']:.1f} to {100 * v['high']:.1f})"
                               for k, v in levels[level].items() if k != "counts"}, levels[level]["counts"])


# Rescoring


@contextlib.contextmanager
def reusing(model, threads=2):
    """fastlm.Model.score, but a message's hypotheses share one reading of their context. `check` compares the two."""
    import ctypes as C

    import fastlm

    lib = fastlm._lib
    lib.llama_memory_seq_rm.restype = C.c_bool
    lib.llama_memory_seq_rm.argtypes = [C.c_void_p, C.c_int32, C.c_int32, C.c_int32]
    with fastlm.Model(model, threads=threads, n_ctx=1024) as m:
        memory = lib.llama_get_memory(m.ctx)
        held = []

        def decode(tokens, at, first):
            n = len(tokens)
            one = (C.c_int32 * 1)(0)
            seqs = (C.POINTER(C.c_int32) * n)(*([C.cast(one, C.POINTER(C.c_int32))] * n))
            batch = fastlm.Batch(n, (C.c_int32 * n)(*tokens), None, (C.c_int32 * n)(*range(at, at + n)),
                                 (C.c_int32 * n)(*([1] * n)), seqs, (C.c_int8 * n)(*[i >= first for i in range(n)]))
            if lib.llama_decode(m.ctx, batch) != 0:
                raise RuntimeError("decode failed")

        def score(prefix, text):
            before, after = m.tokenize(prefix, special=True), m.tokenize(text)
            start = before[:-1]
            if held != start:
                lib.llama_memory_clear(memory, True)
                if start:
                    decode(start, 0, len(start) - 1)
                held[:] = start
            lib.llama_memory_seq_rm(memory, 0, len(start), -1)
            decode(before[-1:] + after, len(start), 0)
            rows = np.ctypeslib.as_array(lib.llama_get_logits(m.ctx), shape=(len(after) + 1, m.n_vocab))[:-1].astype(np.float64)
            top = rows.max(axis=1)
            return float((rows[np.arange(len(after)), after] - top - np.log(np.exp(rows - top[:, None]).sum(axis=1))).sum())

        yield score


def check(model):
    """The two ways of scoring must agree."""
    from fastlm import Model

    rows = tuning()[:60]
    items = [(rescore.prefix(r, True), rescore.cased(h["text"])) for r in rows for m in r["messages"] for h in m["hypotheses"] if h["text"]]
    start = time.time()
    with reusing(MODELS[model]) as score:
        quick = [score(*it) for it in items]
    middle = time.time()
    with Model(MODELS[model], threads=3, n_ctx=1024) as m:
        slow = [m.score(*it)[0] for it in items]
    gap = max(abs(a - b) for a, b in zip(quick, slow))
    print(f"{model}: {len(items)} scores, largest difference {gap:.5f}, {middle - start:.1f} s against {time.time() - middle:.1f} s")


def lm(model):
    path = CACHE / f"lm-{model}.json"
    cache = json.loads(path.read_text()) if path.exists() else {}
    rows = tuning() + held_out("val") + held_out("vctk")
    todo = sorted({json.dumps([rescore.prefix(r, True), rescore.cased(h["text"])])
                   for r in rows for m in r["messages"] for h in m["hypotheses"] if h["text"]} - cache.keys())
    start = time.time()
    print(model, len(todo), "to score", flush=True)
    if model == "trigram":
        sys.path.insert(0, str(ROOT / "tools/stt-spike"))
        from phrases import Ngrams

        grams = Ngrams(ROOT / "tools/stt-spike/dl/librispeech-lm/3-gram.pruned.1e-7.arpa.gz")
        cache |= {k: grams.sentence(words(json.loads(k)[1])) * float(np.log(10)) for k in todo}
    else:
        with reusing(MODELS[model]) as score:
            for i, k in enumerate(todo, 1):
                cache[k] = score(*json.loads(k))
                if i % 2000 == 0:
                    path.write_text(json.dumps(cache))
                    print(f"  {i} of {len(todo)}, {time.time() - start:.0f} s", flush=True)
    path.write_text(json.dumps(cache))
    print(f"  done in {time.time() - start:.0f} s", flush=True)


def cached(model):
    return json.loads((CACHE / f"lm-{model}.json").read_text())


def everyday(cs):
    return sum(c["everyday_err"] + c["ins"] for c in cs) / sum(c["everyday"] for c in cs)


def tune(name):
    rows = tuning()
    refs = [words(r["ref"]) for r in rows]
    base = [counts(ref, words(shown(r))) for ref, r in zip(refs, rows)]
    cache = cached("trigram" if name in ("engine", "trigram") else "base" if name == "base" else "instruct")
    memo = {}

    def score(text, i):
        if (i, text) not in memo:
            memo[i, text] = counts(refs[i], words(text))
        return memo[i, text]

    grid = []
    for lam in (0,) if name == "engine" else rescore.LAMS[1:] if name in VARIANTS else rescore.LAMS:
        for beta in (0,) if name == "engine" else rescore.BETAS:
            for delta in harm.DELTAS if name in VARIANTS else (None,):
                if name in VARIANTS:
                    texts = [harm.choose(r, cache, lam, beta, name, delta) for r in rows]
                else:
                    texts = [rescore.choose(r, cache, True, lam, beta) for r in rows]
                new = [score(t, i) for i, t in enumerate(texts)]
                harmed = sum(b["exact"] and not n["exact"] for b, n in zip(base, new)) / len(rows)
                grid.append({"lam": lam, "beta": beta, "delta": delta, "everyday_wer": everyday(new), "harm": harmed})
    allowed = [g for g in grid if name not in VARIANTS or g["harm"] <= harm.HARM_LIMIT]
    best = min(allowed, key=lambda g: (g["everyday_wer"], -(g["delta"] or 0), g["lam"], g["beta"]))
    out = {"name": name, "clips": len(rows), "before": everyday(base), "chosen": best, "grid": grid}
    (RAW / f"tune-{name}.json").write_text(json.dumps(out, indent=1))
    print(name, len(rows), "clips, before", round(out["before"], 4), "chosen", best, flush=True)


def final():
    fixes = {c["clip"]: c["after"] for c in map(json.loads, open(CORRECTIONS))}
    names = ("engine", "trigram", "base", "instruct", *VARIANTS)
    chosen = {n: json.loads((RAW / f"tune-{n}.json").read_text())["chosen"] for n in names}
    caches = {m: cached(m) for m in MODELS}
    out = {}
    for part in ("val", "vctk"):
        rows = held_out(part)
        for r in rows:
            ref = words(r["ref"])
            r["shown"] = counts(ref, words(shown(r)))
            r["correction model"] = counts(ref, words(fixes.get(r["clip"], shown(r))))
            for n, g in chosen.items():
                if n in VARIANTS:
                    text = harm.choose(r, caches["instruct"], g["lam"], g["beta"], n, g["delta"])
                else:
                    text = rescore.choose(r, caches["trigram" if n == "engine" else n], True, g["lam"], g["beta"])
                r[n] = counts(ref, words(text))
        out[part] = {"shown": rate(rows, "shown", "everyday_wer")}
        for n in ("correction model", *names):
            p = paired(rows, "shown", n, "everyday_wer")
            out[part][n] = {**rate(rows, n, "everyday_wer"), **p, "relative": p["diff"] / out[part]["shown"]["value"],
                            "harmed": sum(r["shown"]["exact"] and not r[n]["exact"] for r in rows) / len(rows),
                            "fixed": sum(r[n]["exact"] and not r["shown"]["exact"] for r in rows) / len(rows),
                            "setting": chosen.get(n)}
        out[part]["instruct against engine"] = paired(rows, "engine", "instruct", "everyday_wer")
        out[part]["instruct against trigram"] = paired(rows, "trigram", "instruct", "everyday_wer")
        out[part]["instruct against correction model"] = paired(rows, "correction model", "instruct", "everyday_wer")
    (RAW / "rescoring.json").write_text(json.dumps(out, indent=1, default=float))
    for part, results in out.items():
        for n, v in results.items():
            head = f"{100 * v['value']:.2f}%" if "value" in v else ""
            tail = f"{100 * v['diff']:+.2f} ({100 * v['ci'][0]:+.2f} to {100 * v['ci'][1]:+.2f})" if "ci" in v else ""
            rest = f"rel {100 * v['relative']:+.1f}% harmed {100 * v['harmed']:.2f}% fixed {100 * v['fixed']:.2f}%" if "harmed" in v else ""
            print(part, n, head, tail, rest, f"{v.get('better', '')} better {v.get('worse', '')} worse")


def export(name, path):
    with open(path, "w") as f:
        for r in held_out(name):
            for i, m in enumerate(r["messages"]):
                guesses = [x for h in m["hypotheses"] for x in (repr(h["score"]), h["text"])]
                f.write("\t".join([r["clip"], str(i), m["text"], *guesses]) + "\n")


if __name__ == "__main__":
    CACHE.mkdir(exist_ok=True)
    {"export": export, "marking": marking, "lm": lm, "check": check, "tune": tune, "final": final}[sys.argv[1]](*sys.argv[2:])
