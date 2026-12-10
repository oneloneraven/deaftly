"""Spike #448, approach A: rescore the beam's hypotheses with a small language model.

Each message's hypotheses are scored as   acoustic + lam * language + beta * words   and the best is shown instead.
lam and beta are chosen on EdAcc dev only. Test and VCTK are scored once with the chosen pair (--final).

Usage:
  rescore.py score MODEL [--context]     score every hypothesis, cached in work/lmscores/
  rescore.py tune MODEL [--context]      grid on dev; writes work/rescore-<model>.json
  rescore.py final MODEL [--context]     evaluate the tuned pair on test and VCTK; appends to work/final-log.jsonl
"""
import json
import sys
import time

from common import WORK, cluster_bootstrap, counts, sign_test, summary, words
from common import WORK as _W  # noqa: F401
from dataset import load, shown

LAMS = (0, 0.1, 0.2, 0.3, 0.5, 0.75, 1)
BETAS = (0, 0.5, 1, 2)


def cased(text):
    """How the app shows a message: sentence case, with I capitalised."""
    ws = [("I" + w[1:]) if w == "i" or w.startswith("i'") else w for w in text.split()]
    s = " ".join(ws)
    return s[:1].upper() + s[1:]


CONTEXT_WORDS = 60


def prefix(row, context):
    # Only the last 60 words of the previous message: a few earlier segments run to over a thousand words.
    recent = " ".join(row["context"].split()[-CONTEXT_WORDS:])
    return "\n" + (cased(recent) + "\n" if context and recent else "")


def cache_path(model, context):
    return WORK / "lmscores" / f"{model}{'-ctx' if context else ''}.json"


def subsample(rows, n, seed=448):
    """A fixed random subsample of EdAcc dev clips, drawn from the full clip list (not from whatever results exist yet),
    so it is the same set whenever it is computed. Clips without a phone result yet are left out."""
    import random

    from common import conversation, load_meta

    split = json.load(open(WORK / "split.json"))
    dev = sorted(c for c, m in load_meta().items() if m["set"] == "edacc" and split[conversation(m)] == "dev")
    random.Random(seed).shuffle(dev)
    chosen = set(dev[:n])
    return [r for r in rows if r["clip"] in chosen]


def rows_for(which):
    rows = load()
    if which == "screen":
        return subsample([r for r in rows if r["part"] == "dev"], 1000)
    if which == "dev":
        return [r for r in rows if r["part"] == "dev"]
    if which == "final":
        return [r for r in rows if r["part"] in ("test", "vctk")]
    if which in ("test", "vctk"):
        return [r for r in rows if r["part"] == which]
    if which == "all":
        return rows
    raise ValueError(which)


def score(model, context, which="screen"):
    rows = rows_for(which)
    items = sorted({(prefix(r, context), cased(h["text"])) for r in rows for m in r["messages"] for h in m["hypotheses"] if h["text"]})
    path = cache_path(model, context)
    path.parent.mkdir(exist_ok=True)
    cache = json.load(open(path)) if path.exists() else {}
    todo = [it for it in items if json.dumps(list(it)) not in cache]
    print(f"{model} {which}: {len(items)} hypotheses, {len(todo)} to score", flush=True)
    t0 = time.time()
    if model == "trigram":
        import math
        import sys as _s

        _s.path.insert(0, str(WORK.parents[1] / "stt-spike"))
        from phrases import Ngrams

        lm = Ngrams(WORK.parents[1] / "stt-spike/dl/librispeech-lm/3-gram.pruned.1e-7.arpa.gz")
        for it in todo:
            cache[json.dumps(list(it))] = lm.sentence(words(it[1])) * math.log(10)
    else:
        from fastlm import Model

        with Model(model, n_ctx=1024) as m:
            for i, it in enumerate(todo):
                cache[json.dumps(list(it))] = m.score(*it)[0]
                if (i + 1) % 2000 == 0:
                    json.dump(cache, open(path, "w"))
                    print(f"  {i + 1}/{len(todo)} {time.time() - t0:.0f}s", flush=True)
    json.dump(cache, open(path, "w"))
    print(f"  done {time.time() - t0:.0f}s", flush=True)


def choose(row, cache, context, lam, beta, gate=None):
    """Pick a hypothesis per message by am + lam*lm + beta*words. With a gate, the shown text is kept unless it is
    one of the hypotheses and the best one beats it by more than gate; otherwise the best hypothesis is taken."""
    out = []
    for m in row["messages"]:
        hyps = [h for h in m["hypotheses"] if h["text"]]
        if not hyps:
            out.append(m["text"])
            continue
        p = prefix(row, context)
        total = lambda h: h["score"] + lam * cache[json.dumps([p, cased(h["text"])])] + beta * len(h["text"].split())
        best = max(hyps, key=total)
        if gate is not None:
            current = next((h for h in hyps if h["text"].lower() == m["text"].lower()), None)
            if current is None or total(best) - total(current) <= gate:
                out.append(m["text"])
                continue
        out.append(best["text"])
    return " ".join(out)


def evaluate(rows, cache, context, lam, beta, gate=None):
    base, new = [], []
    for r in rows:
        ref = words(r["ref"])
        base.append(counts(ref, words(shown(r))))
        new.append(counts(ref, words(choose(r, cache, context, lam, beta, gate))))
    return base, new


def compare(rows, base, new):
    clusters = [r["cluster"] for r in rows]
    pairs = list(zip(base, new))
    err = lambda c: c["sub"] + c["del"] + c["ins"]
    better = sum(1 for b, n in pairs if err(n) < err(b))
    worse = sum(1 for b, n in pairs if err(n) > err(b))
    harmed = sum(1 for b, n in pairs if b["exact"] and not n["exact"])
    fixed = sum(1 for b, n in pairs if not b["exact"] and n["exact"])
    sb, sn = summary(base), summary(new)
    diff = cluster_bootstrap(pairs, clusters, lambda s: summary([x[1] for x in s])["everyday_wer"] - summary([x[0] for x in s])["everyday_wer"])
    return {"n": len(rows), "base_everyday_wer": sb["everyday_wer"], "new_everyday_wer": sn["everyday_wer"],
            "base_wer": sb["wer"], "new_wer": sn["wer"], "diff_everyday_ci": diff,
            "rel_change": (sn["everyday_wer"] - sb["everyday_wer"]) / sb["everyday_wer"],
            "better": better, "worse": worse, "sign_p": sign_test(better, worse),
            "harm_rate": harmed / len(rows), "harmed": harmed, "fixed": fixed}


def tune(model, context, which="screen"):
    cache = json.load(open(cache_path(model, context)))
    rows = rows_for(which)
    grid = []
    for lam in LAMS:
        for beta in BETAS:
            base, new = evaluate(rows, cache, context, lam, beta)
            sb, sn = summary(base), summary(new)
            grid.append({"lam": lam, "beta": beta, "everyday_wer": sn["everyday_wer"], "wer": sn["wer"]})
            pass
    best = min(grid, key=lambda g: (g["everyday_wer"], g["lam"], g["beta"]))
    out = {"model": model, "context": context, "rows": which, "dev_clips": len(rows), "grid": grid, "best": best}
    json.dump(out, open(WORK / f"rescore-{which}-{model}{'-ctx' if context else ''}.json", "w"), indent=1)
    print(f"{model}{' ctx' if context else ''} {which}: shown {summary(base)['everyday_wer']:.4f}, best {best}", flush=True)


def final(model, context, which=None):
    # λ and β come from tuning on the 1,000-clip dev screening subsample (strategy amendment 4).
    tuned = json.load(open(WORK / f"rescore-screen-{model}{'-ctx' if context else ''}.json"))["best"]
    cache = json.load(open(cache_path(model, context)))
    rows = load()
    results = {}
    for part in ("screen", "test", "vctk"):
        rs = rows_for("screen") if part == "screen" else [r for r in rows if r["part"] == part]
        base, new = evaluate(rs, cache, context, tuned["lam"], tuned["beta"])
        results[part] = compare(rs, base, new)
    entry = {"approach": "A", "model": model, "context": context, "lam": tuned["lam"], "beta": tuned["beta"],
             "time": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "results": results}
    with open(WORK / "final-log.jsonl", "a") as fh:
        fh.write(json.dumps(entry) + "\n")
    print(json.dumps(entry, indent=1))


if __name__ == "__main__":
    cmd, model = sys.argv[1], sys.argv[2]
    ctx = "--context" in sys.argv
    which = next((a.split("=", 1)[1] for a in sys.argv if a.startswith("--rows=")), "screen")
    {"score": score, "tune": tune, "final": final}[cmd](model, ctx, which)
