"""Spike #448, E1 and E2: the shipped pipeline's accuracy, marking, suggestions, endpointing and speed, from the phone's logs.

Usage: baseline.py [vctk|edacc|all]   Writes work/baseline-<set>.json and prints a Markdown report.
"""
import collections
import json
import sys

import numpy as np

from common import WORK, cluster_bootstrap, counts, sign_test, summary, words
from dataset import load, shown

LEVELS = ("UnknownWords", "Tight", "Medium")


def ci(rows, key, field):
    lo, hi = cluster_bootstrap(rows, [r["cluster"] for r in rows], lambda s: summary([x[key] for x in s])[field])
    return lo, hi


def pct(x):
    return f"{100 * x:.1f}%"


def marking(rows):
    """Per level: marks on wrong words / all marks, wrong words marked / all wrong words; suggestion hits for marked errors.
    Alignment is per clip between the shown text (all messages) and the reference."""
    import jiwer

    out = {lvl: collections.Counter() for lvl in LEVELS}
    for r in rows:
        ref = words(r["ref"])
        hyp_tokens, mark_sets = [], {lvl: [] for lvl in LEVELS}
        for m in r["messages"]:
            base = len(hyp_tokens)
            toks = words(m["text"])
            # Marks are character spans in the shown text; map them to normalised word positions by word order.
            raw = m["text"].split()
            spans, pos = [], 0
            for w in raw:
                start = m["text"].index(w, pos)
                spans.append((start, start + len(w)))
                pos = start + len(w)
            raw_to_norm = []
            n = 0
            for w in raw:
                k = len(words(w))
                raw_to_norm.append(list(range(base + n, base + n + k)))
                n += k
            if n != len(toks):
                raw_to_norm = None
            hyp_tokens += toks
            for lvl in LEVELS:
                for mk in m["marks"][lvl]:
                    idx = set()
                    if raw_to_norm is not None:
                        for i, (a, b) in enumerate(spans):
                            if a < mk["end"] and b > mk["start"]:
                                idx.update(raw_to_norm[i])
                    mark_sets[lvl].append((idx, [words(a) for a in mk["alternatives"]]))
        wrong = set()
        right_ref_for = {}
        if ref and hyp_tokens:
            al = jiwer.process_words(" ".join(ref), " ".join(hyp_tokens)).alignments[0]
            for ch in al:
                if ch.type == "equal":
                    continue
                if ch.type in ("substitute", "insert"):
                    for j in range(ch.hyp_start_idx, ch.hyp_end_idx):
                        wrong.add(j)
                        right_ref_for[j] = ref[ch.ref_start_idx:ch.ref_end_idx]
        elif hyp_tokens:
            wrong = set(range(len(hyp_tokens)))
        for lvl in LEVELS:
            c = out[lvl]
            c["words"] += len(hyp_tokens)
            c["wrong"] += len(wrong)
            marked = set()
            for idx, alts in mark_sets[lvl]:
                c["marks"] += 1
                marked |= idx
                hit = bool(idx & wrong)
                c["marks_on_wrong"] += hit
                if hit:
                    truth = [right_ref_for[j] for j in sorted(idx & wrong) if j in right_ref_for]
                    truth = truth[0] if truth else None
                    if truth:
                        c["marked_sub"] += 1
                        c["suggest_top1"] += bool(alts) and alts[0] == truth
                        c["suggest_top3"] += any(a == truth for a in alts[:3])
            c["wrong_marked"] += len(marked & wrong)
            c["right_marked"] += len(marked - wrong)
    return out


def report(rows, title):
    for r in rows:
        r["c_greedy"] = counts(words(r["ref"]), words(shown(r)))
        beam = " ".join(m["hypotheses"][0]["text"] if m["hypotheses"] else m["text"] for m in r["messages"])
        r["c_beam"] = counts(words(r["ref"]), words(beam))
    g = summary([r["c_greedy"] for r in rows])
    b = summary([r["c_beam"] for r in rows])
    res = {"title": title, "n": len(rows), "clusters": len({r["cluster"] for r in rows}), "greedy": g, "beam_top": b}
    for key, name in (("c_greedy", "greedy"), ("c_beam", "beam_top")):
        for field in ("wer", "everyday_wer", "sentence_err"):
            res[f"{name}_{field}_ci"] = ci(rows, key, field)
    better = sum(1 for r in rows if r["c_beam"]["sub"] + r["c_beam"]["del"] + r["c_beam"]["ins"] < r["c_greedy"]["sub"] + r["c_greedy"]["del"] + r["c_greedy"]["ins"])
    worse = sum(1 for r in rows if r["c_beam"]["sub"] + r["c_beam"]["del"] + r["c_beam"]["ins"] > r["c_greedy"]["sub"] + r["c_greedy"]["del"] + r["c_greedy"]["ins"])
    res["beam_vs_greedy"] = {"better": better, "worse": worse, "p": sign_test(better, worse),
                             "diff_everyday_ci": cluster_bootstrap(rows, [r["cluster"] for r in rows],
                                 lambda s: summary([x["c_beam"] for x in s])["everyday_wer"] - summary([x["c_greedy"] for x in s])["everyday_wer"])}
    res["no_message"] = sum(1 for r in rows if not r["messages"])
    res["multi_message"] = sum(1 for r in rows if len(r["messages"]) > 1)
    rtf = np.array([r["rtf"] for r in rows])
    slow = np.array([r["slowest_chunk_us"] for r in rows]) / 1000
    res["rtf_mean"], res["rtf_p95"] = float(rtf.mean()), float(np.percentile(rtf, 95))
    res["slowest_chunk_ms_p95"], res["slowest_chunk_ms_max"] = float(np.percentile(slow, 95)), float(slow.max())
    res["pss_mb_max"] = max(r["pss_kb"] for r in rows) * 1024 / 1e6  # Android reports KiB; MB here is 10^6 bytes.
    res["load_ms_median"] = float(np.median([r["load_ms"] for r in rows]))
    ends = [(m["end_sample"] / 16000 - r["audio_s"]) for r in rows for m in r["messages"][-1:]]
    res["endpoint_after_audio_s_median"] = float(np.median(ends)) if ends else None
    res["marking"] = {k: dict(v) for k, v in marking(rows).items()}
    return res


def print_report(res):
    g, b = res["greedy"], res["beam_top"]
    print(f"## {res['title']}: {res['n']} clips, {res['clusters']} clusters, {g['ref']} reference words "
          f"({g['everyday']} everyday, {g['rare']} rare, {g['unlisted']} unlisted)\n")
    print("| | Shown (greedy) | Beam top |\n|---|---|---|")
    for field, label in (("everyday_wer", "Everyday word error rate"), ("wer", "Word error rate"), ("sentence_err", "Sentence error rate")):
        lo, hi = res[f"greedy_{field}_ci"]
        lo2, hi2 = res[f"beam_top_{field}_ci"]
        print(f"| {label} | {pct(g[field])} ({pct(lo)} to {pct(hi)}) | {pct(b[field])} ({pct(lo2)} to {pct(hi2)}) |")
    print(f"| Rare word recall | {pct(g['rare_recall'])} | {pct(b['rare_recall'])} |")
    print(f"| Unlisted word recall | {pct(g['unlisted_recall'])} | {pct(b['unlisted_recall'])} |")
    v = res["beam_vs_greedy"]
    print(f"\nBeam top against shown: {v['better']} clips better, {v['worse']} worse, sign test p = {v['p']:.3g}; "
          f"everyday WER difference 95% CI {pct(v['diff_everyday_ci'][0])} to {pct(v['diff_everyday_ci'][1])}\n")
    print(f"No message: {res['no_message']}; more than one message: {res['multi_message']}")
    print(f"Real-time factor mean {res['rtf_mean']:.3f}, p95 {res['rtf_p95']:.3f}; slowest chunk p95 {res['slowest_chunk_ms_p95']:.0f} ms, "
          f"max {res['slowest_chunk_ms_max']:.0f} ms; PSS max {res['pss_mb_max']:.0f} MB; model load median {res['load_ms_median']:.0f} ms; "
          f"last message at median {res['endpoint_after_audio_s_median']:.2f} s after the audio ends\n")
    print("| Level | Marks | Marks on wrong words | Wrong words marked | Correct words marked | Suggestion 1 right | Top 3 right |\n|---|---|---|---|---|---|---|")
    for lvl, c in res["marking"].items():
        prec = c.get("marks_on_wrong", 0) / max(c.get("marks", 0), 1)
        rec = c.get("wrong_marked", 0) / max(c.get("wrong", 0), 1)
        fp = c.get("right_marked", 0) / max(c.get("words", 0) - c.get("wrong", 0), 1)
        ms = max(c.get("marked_sub", 0), 1)
        print(f"| {lvl} | {c.get('marks', 0)} | {pct(prec)} | {pct(rec)} | {pct(fp)} | "
              f"{c.get('suggest_top1', 0)}/{c.get('marked_sub', 0)} ({pct(c.get('suggest_top1', 0) / ms)}) | "
              f"{c.get('suggest_top3', 0)}/{c.get('marked_sub', 0)} ({pct(c.get('suggest_top3', 0) / ms)}) |")
    print()


def main(which):
    rows = load()
    groups = []
    if which in ("vctk", "all"):
        v = [r for r in rows if r["set"] == "vctk"]
        groups.append(("VCTK, all conditions", v))
        for cond in sorted({r["condition"] for r in v}):
            groups.append((f"VCTK, {cond}", [r for r in v if r["condition"] == cond]))
        for acc in sorted({r["accent"] for r in v}):
            groups.append((f"VCTK, {acc} accent, all conditions", [r for r in v if r["accent"] == acc]))
    if which in ("edacc", "all"):
        e = [r for r in rows if r["set"] == "edacc"]
        groups.append(("EdAcc, all", e))
        groups.append(("EdAcc, dev", [r for r in e if r["part"] == "dev"]))
        groups.append(("EdAcc, test", [r for r in e if r["part"] == "test"]))
        from split import FAMILIES

        fam = lambda a: next((k for k, v in FAMILIES.items() if a in v), "Europe, US and other")
        for f in sorted({fam(r["accent"]) for r in e}):
            groups.append((f"EdAcc, {f} speakers", [r for r in e if fam(r["accent"]) == f]))
    out = []
    for title, rs in groups:
        if rs:
            res = report(rs, title)
            print_report(res)
            out.append(res)
    json.dump(out, open(WORK / f"baseline-{which}.json", "w"), indent=1, default=float)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "all")
