"""Spike #481: laptop timing of candidate generation and pruned AMI trigram lookups per message."""
import sys, time, statistics
sys.path.insert(0, ".")
import corr
rows = corr.validation_rows()
ami = corr.ami_lm()
f = corr.Featurer.__new__(corr.Featurer); f.ami = ami
empty = {k: [] for k in corr.GRAMMAR_RULES}
msgs = [m for r in rows for m in r["messages"]]
times = []
for m in msgs:
    t0 = time.perf_counter()
    toks, words, shown, cands, level, ctx = corr.message_candidates(m["text"], m.get("hypotheses", []), m.get("marks", {}), empty)
    for (i1, i2, rep) in cands:
        new = words[:i1] + list(rep) + words[i2:]
        f.lm(ami, words, max(i1 - 2, 0), i2 + 3); f.lm(ami, new, max(i1 - 2, 0), i1 + len(rep) + 3)
    times.append((time.perf_counter() - t0) * 1000)
times.sort()
print(f"messages {len(times)} median {statistics.median(times):.3f} ms p95 {times[int(.95*len(times))]:.3f} ms max {times[-1]:.3f} ms")
