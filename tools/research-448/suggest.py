"""Spike #448, approach B: rank the suggestions for a marked word with a language model.

For every marked single word that is wrong (aligned to a one-word reference), the candidates are the app's own
suggestions as shown (engine alternatives first) followed by the app's Suggester's 20-deep list (SuggestionPoolProbe).
Each candidate is put into the sentence and the whole sentence is scored. Measured: is the reference word suggestion 1,
or in the top 3, under the shipped order and under the language model's order?

Usage: suggest.py pool-in ; suggest.py run MODEL ROWS [--level=Tight] ; ROWS: screen | test | vctk
"""
import json
import sys
import time

import jiwer

from common import WORK, cluster_bootstrap, words
from rescore import cased, rows_for

POOL_IN = WORK / "pool-in.txt"
POOL_OUT = WORK / "pool-out.tsv"


def pool_in():
    ws = set()
    for name in ("vctk-results.jsonl", "edacc-results.jsonl"):
        for line in open(WORK / name):
            for m in json.loads(line)["messages"]:
                for lvl in ("UnknownWords", "Tight", "Medium"):
                    for mk in m["marks"][lvl]:
                        if " " not in mk["word"]:
                            ws.add(mk["word"].lower())
    POOL_IN.write_text("\n".join(sorted(ws)) + "\n")
    print(len(ws), "words")


def cases(rows, level):
    """(row, message text, word index in message, marked word, shown alternatives, reference word)."""
    out = []
    for r in rows:
        ref = words(r["ref"])
        for msg in r["messages"]:
            pieces = msg["text"].split()
            norm = [words(p) for p in pieces]
            if any(len(n) != 1 for n in norm) or not ref:
                continue
            flat = [n[0] for n in norm]
            truth = {}
            for ch in jiwer.process_words(" ".join(ref), " ".join(flat)).alignments[0]:
                if ch.type == "substitute":
                    for k, j in enumerate(range(ch.hyp_start_idx, ch.hyp_end_idx)):
                        truth[j] = ref[ch.ref_start_idx + k]
            pos, spans = 0, []
            for p in pieces:
                s = msg["text"].index(p, pos)
                spans.append((s, s + len(p)))
                pos = s + len(p)
            for mk in msg["marks"][level]:
                idx = [i for i, (a, b) in enumerate(spans) if a < mk["end"] and b > mk["start"]]
                if len(idx) == 1 and idx[0] in truth:
                    out.append((r, msg["text"], idx[0], mk["word"].lower(), [a.lower() for a in mk["alternatives"]], truth[idx[0]]))
    return out


def run(model_name, which, level):
    pools = {}
    for line in open(POOL_OUT):
        w, s = line.rstrip("\n").split("\t")
        pools[w] = [x for x in s.split("|") if x]
    rows = rows_for(which)
    cs = cases(rows, level)
    missing = sum(1 for c in cs if c[3] not in pools)
    cand_lists = []
    for r, text, i, word, shown_alts, truth in cs:
        cands = []
        for a in shown_alts + pools.get(word, []):
            if a not in cands and " " not in a:
                cands.append(a)
        cand_lists.append(cands)
    t0 = time.time()
    scores = {}
    if model_name != "none":
        from fastlm import Model

        with Model(model_name) as m:
            for (r, text, i, word, shown_alts, truth), cands in zip(cs, cand_lists):
                pieces = text.split()
                for a in cands:
                    sent = cased(" ".join(pieces[:i] + [a] + pieces[i + 1:]).lower())
                    if sent not in scores:
                        scores[sent] = m.score("\n", sent)[0]
    per = []
    for (r, text, i, word, shown_alts, truth), cands in zip(cs, cand_lists):
        pieces = text.split()
        hit = lambda lst, k: any(words(a) == [truth] for a in lst[:k])
        rec = {"cluster": r["cluster"], "shipped1": hit(shown_alts, 1), "shipped3": hit(shown_alts, 3), "pool": hit(cands, len(cands))}
        if scores:
            ranked = sorted(cands, key=lambda a: -scores[cased(" ".join(pieces[:i] + [a] + pieces[i + 1:]).lower())])
            n_engine = sum(1 for a in shown_alts if a in cands[:len(shown_alts)])
            rec["lm1"], rec["lm3"] = hit(ranked, 1), hit(ranked, 3)
            # Variant: keep the shipped first suggestion (the engine's own alternative) and let the model order the rest.
            keep = shown_alts[:1] + [a for a in ranked if a not in shown_alts[:1]]
            rec["keep1"], rec["keep3"] = hit(keep, 1), hit(keep, 3)
        per.append(rec)
    res = {"model": model_name, "rows": which, "level": level, "cases": len(per), "pool_missing": missing,
           "secs": round(time.time() - t0)}
    for k in ("shipped1", "shipped3", "pool", "lm1", "lm3", "keep1", "keep3"):
        if per and k in per[0]:
            res[k] = sum(p[k] for p in per) / len(per)
    if scores:
        for a, b in (("lm1", "shipped1"), ("lm3", "shipped3"), ("keep3", "shipped3")):
            res[f"{a}_minus_{b}_ci"] = cluster_bootstrap(per, [p["cluster"] for p in per],
                                                       lambda s: sum(x[a] for x in s) / len(s) - sum(x[b] for x in s) / len(s),
                                                       n=2000 if which == "screen" else 10_000)
    with open(WORK / ("final-log.jsonl" if which in ("final", "test", "vctk") else "tune-log.jsonl"), "a") as fh:
        fh.write(json.dumps({"approach": "B", **res, "time": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())}) + "\n")
    print(json.dumps(res), flush=True)


if __name__ == "__main__":
    if sys.argv[1] == "pool-in":
        pool_in()
    else:
        lvl = next((a.split("=")[1] for a in sys.argv if a.startswith("--level=")), "Tight")
        run(sys.argv[2], sys.argv[3], lvl)
