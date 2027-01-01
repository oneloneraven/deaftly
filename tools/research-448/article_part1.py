"""Every figure in Sections 5.1 to 5.4 of the article "Part I: The Engine and Model" (deaftly.com), from published files.

Conversation is EdAcc's validation split and read speech is VCTK, both from spike #487's phone run, which put 0.5 s of
silence before each clip. Accents are compared on EdAcc's test split. The correction model is the one the app ships.

It needs jiwer and numpy, the word lists that the app's Gradle build generates, and SCOWL (see common.py).

Usage: article_part1.py               score the published runs and write docs/spikes/487-edge-words/raw/article-part1.json
       article_part1.py corrections   write article-corrections.jsonl, what the correction model changed, from corr.py's caches
"""
import gzip
import json
import os
import pickle
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np

from common import ROOT, SEED, conversation, counts, sign_test, summary, words
from split import FAMILIES

RAW = ROOT / "docs/spikes/487-edge-words/raw"
FIRST = ROOT / "docs/spikes/448-voice-typing-evidence/raw"
LEAD_SECONDS = 0.5
CORRECTIONS = RAW / "article-corrections.jsonl"


def lines(path):
    with gzip.open(path, "rt") as f:
        return [json.loads(line) for line in f if line.strip()]


def rows_of(metas, *runs):
    meta = {m["clip"]: m for m in lines(metas)}
    rows = []
    for r in (r for run in runs for r in lines(run)):
        m = meta[r["clip"]]
        cluster = m["speaker"] if m["set"] == "vctk" else conversation(dict(m, set="edacc"))
        rows.append({**r, "ref": m["ref"], "accent": m["accent"], "audio_s": m["audio_s"], "condition": m["condition"],
                     "cluster": cluster})
    return rows


def shown(row):
    return " ".join(m["text"] for m in row["messages"])


def family(accent):
    return next((k for k, v in FAMILIES.items() if accent in v), "Europe, US and other")


def corrected(name):
    """The messages the correction model changes: clip, text before and text after."""
    os.environ.update(CORR_RUN="lead", CORR_TAG="-lead-p1")
    import corr

    model, names, threshold = pickle.load(open(corr.OUT / f"model-final{corr.TAG}.pkl", "rb"))
    segs = corr.cached(name)
    all_names, x, _ = corr.matrix(segs)
    p = model.predict_proba(x[:, [all_names.index(n) for n in names]])[:, 1]
    out = []
    for s, scores in zip(segs, corr.split_scores(segs, p)):
        taken = corr.choose(s, scores, threshold)
        if taken:
            out.append({"clip": s["clip"], "before": " ".join(s["words"]), "after": " ".join(corr.apply(s["words"], taken))})
    return out


def errs(c):
    return c["sub"] + c["del"] + c["ins"]


PARTS = {"wer": (("sub", "del", "ins"), "ref"), "everyday_wer": (("everyday_err", "ins"), "everyday")}


def resampled(rows, key, field, n=10_000):
    """common.cluster_bootstrap's resamples, from totals per cluster instead of from every clip, so the same intervals."""
    clusters = sorted({r["cluster"] for r in rows})
    index = {k: i for i, k in enumerate(clusters)}
    top, bottom = np.zeros(len(clusters)), np.zeros(len(clusters))
    wrong, of = PARTS[field]
    for r in rows:
        top[index[r["cluster"]]] += sum(r[key][k] for k in wrong)
        bottom[index[r["cluster"]]] += r[key][of]
    rng = np.random.default_rng(SEED)
    picks = np.array([rng.integers(0, len(clusters), len(clusters)) for _ in range(n)])
    return top.sum() / bottom.sum(), top[picks].sum(1) / np.maximum(bottom[picks].sum(1), 1)


def rate(rows, key, field="wer"):
    value, samples = resampled(rows, key, field)
    low, high = np.percentile(samples, [2.5, 97.5])
    return {"value": value, "low": low, "high": high}


def paired(rows, a, b, field="wer"):
    better = sum(errs(r[b]) < errs(r[a]) for r in rows)
    worse = sum(errs(r[b]) > errs(r[a]) for r in rows)
    (va, sa), (vb, sb) = resampled(rows, a, field), resampled(rows, b, field)
    return {"diff": vb - va, "ci": list(np.percentile(sb - sa, [2.5, 97.5])), "better": better, "worse": worse,
            "p": sign_test(better, worse), "net": sum(errs(r[b]) - errs(r[a]) for r in rows)}


def score(args):
    title, rows, fixes, lead = args
    for r in rows:
        ref, text = words(r["ref"]), words(shown(r))
        r["shown"] = counts(ref, text)
        r["beam"] = counts(ref, words(" ".join(m["hypotheses"][0]["text"] if m["hypotheses"] else m["text"]
                                               for m in r["messages"])))
        r["fixed"] = r["shown"]
        if r["clip"] in fixes:
            before, after = fixes[r["clip"]]
            r["mismatch"] = words(before) != text
            r["fixed"] = counts(ref, words(after))
    total = summary([r["shown"] for r in rows])
    silent = [r for r in rows if not r["messages"]]
    rtf = np.array([r["rtf"] for r in rows])
    slow = np.array([r["slowest_chunk_us"] for r in rows]) / 1000
    ends = [r["messages"][-1]["end_sample"] / 16000 - lead - r["audio_s"] for r in rows if r["messages"]]
    return title, {
        "clips": len(rows), "clusters": len({r["cluster"] for r in rows}), "hours": sum(r["audio_s"] for r in rows) / 3600,
        "words": total["ref"], "rare": total["rare"], "unlisted": total["unlisted"], "clips_with_error": total["sentence_err"],
        "wer": rate(rows, "shown"), "everyday_wer": rate(rows, "shown", "everyday_wer"),
        "corrected_wer": rate(rows, "fixed"), "corrected_everyday_wer": rate(rows, "fixed", "everyday_wer"),
        "corrected_clips": sum(r["clip"] in fixes for r in rows), "correction": paired(rows, "shown", "fixed"),
        "correction_input_mismatches": sum(r.get("mismatch", False) for r in rows),
        "beam_wer": rate(rows, "beam"), "beam_everyday_wer": rate(rows, "beam", "everyday_wer"),
        "beam_vs_shown": paired(rows, "shown", "beam", "everyday_wer"),
        "no_message": {"clips": len(silent), "median_s": float(np.median([r["audio_s"] for r in silent])) if silent else None,
                       "one_word_or_none": sum(r["shown"]["ref"] <= 1 for r in silent),
                       "share_of_words": sum(r["shown"]["ref"] for r in silent) / max(total["ref"], 1)},
        "rtf_mean": float(rtf.mean()), "rtf_p95": float(np.percentile(rtf, 95)), "slowest_chunk_ms": float(slow.max()),
        "clips_with_chunk_over_100_ms": int((slow > 100).sum()),
        "pss_mb": max(r["pss_kb"] for r in rows) * 1024 / 1e6, "load_ms": float(np.median([r["load_ms"] for r in rows])),
        "after_audio_s": float(np.median(ends)),
    }


def main():
    fixes = {c["clip"]: (c["before"], c["after"]) for c in map(json.loads, open(CORRECTIONS))}
    vctk = rows_of(FIRST / "meta.jsonl.gz", RAW / "lead-vctk.jsonl.gz")
    val = rows_of(RAW / "meta-edacc-val.jsonl.gz", RAW / "lead-edacc-val.jsonl.gz")
    test = rows_of(FIRST / "meta.jsonl.gz", RAW / "lead-edacc-dev.jsonl.gz", RAW / "lead-edacc-train.jsonl.gz")
    jobs = [("VCTK", vctk, fixes, LEAD_SECONDS)]
    jobs += [(f"VCTK {c}", [r for r in vctk if r["condition"] == c], fixes, LEAD_SECONDS)
             for c in sorted({r["condition"] for r in vctk})]
    jobs.append(("EdAcc validation", val, fixes, LEAD_SECONDS))
    jobs += [(f"EdAcc test, {f} speakers", [r for r in test if family(r["accent"]) == f], {}, LEAD_SECONDS)
             for f in sorted({family(r["accent"]) for r in test})]
    jobs.append(("First run, VCTK", rows_of(FIRST / "meta.jsonl.gz", FIRST / "vctk-results.jsonl.gz"), {}, 0))
    jobs.append(("First run, EdAcc validation", rows_of(RAW / "meta-edacc-val.jsonl.gz", RAW / "no-lead-edacc-val.jsonl.gz"), {}, 0))
    with ProcessPoolExecutor(6) as pool:
        out = dict(pool.map(score, jobs))
    with open(RAW / "article-part1.json", "w") as f:
        json.dump(out, f, indent=1)
    pc = lambda d: f"{100 * d['value']:.2f}% ({100 * d['low']:.1f} to {100 * d['high']:.1f})"
    for t, r in out.items():
        b, c, q = r["beam_vs_shown"], r["correction"], r["no_message"]
        print(f"{t}: {r['clips']} clips, {r['clusters']} clusters, {r['hours']:.2f} h, {r['words']} words, rare {r['rare']}, "
              f"unlisted {r['unlisted']}, clips with error {100 * r['clips_with_error']:.1f}%\n"
              f"  WER {pc(r['wer'])} everyday {pc(r['everyday_wer'])}\n"
              f"  corrected WER {pc(r['corrected_wer'])} everyday {pc(r['corrected_everyday_wer'])}; {r['corrected_clips']} changed, "
              f"net {c['net']}, {c['better']} better {c['worse']} worse, diff ci {100 * c['ci'][0]:+.2f} to {100 * c['ci'][1]:+.2f}, "
              f"input mismatches {r['correction_input_mismatches']}\n"
              f"  beam WER {pc(r['beam_wer'])} everyday {pc(r['beam_everyday_wer'])}; {b['better']} better {b['worse']} worse p {b['p']:.2g}, "
              f"everyday diff {100 * b['diff']:+.2f} ({100 * b['ci'][0]:+.2f} to {100 * b['ci'][1]:+.2f})\n"
              f"  no message {q['clips']}, median {q['median_s']} s, one word or none {q['one_word_or_none']}, words {100 * q['share_of_words']:.2f}%\n"
              f"  rtf {r['rtf_mean']:.3f} p95 {r['rtf_p95']:.3f} slowest {r['slowest_chunk_ms']:.0f} ms, {r['pss_mb']:.0f} MB, "
              f"load {r['load_ms']:.0f} ms, after audio {r['after_audio_s']:.2f} s")


if __name__ == "__main__":
    if sys.argv[1:] == ["corrections"]:
        with open(CORRECTIONS, "w") as f:
            f.writelines(json.dumps(c) + "\n" for name in ("vctk", "edacc_val") for c in corrected(name))
    else:
        main()
