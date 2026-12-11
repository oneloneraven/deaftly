"""Spike #453: where errors and Tight marks fall on EdAcc dev, by error type and rule. Prints a summary."""
import sys, collections, jiwer
sys.path.insert(0, ".")
from common import words, word_class, LEVELS, PROPER_ONLY
from rescore import rows_for
from harm import tokens
which = sys.argv[1] if len(sys.argv) > 1 else "dev"
C = collections.Counter(); ex = collections.defaultdict(collections.Counter)
for r in rows_for(which):
    hyp = []  # (word, msg, start, end)
    for i, m in enumerate(r["messages"]):
        for k, s, e in tokens(m["text"]):
            for w in k.split(): hyp.append((w, i, s, e))
    ref = words(r["ref"])
    def marked(j):
        w, i, s, e = hyp[j]
        return any(sp["start"] <= s and e <= sp["end"] for sp in r["messages"][i]["marks"]["Tight"])
    known = lambda w: w.isdigit() or (LEVELS.get(w, 99) <= 60)
    if not ref or not hyp:
        C["skip"] += 1; continue
    out = jiwer.process_words(" ".join(ref), " ".join(h[0] for h in hyp))
    for ch in out.alignments[0]:
        if ch.type == "equal":
            for j in range(ch.hyp_start_idx, ch.hyp_end_idx):
                C["correct"] += 1
                if marked(j):
                    w = hyp[j][0]
                    kind = "fa_unknown" if not known(w) else "fa_disagree"
                    C[kind] += 1; ex[kind][w] += 1
                    if w in PROPER_ONLY: C["fa_proper"] += 1
        elif ch.type == "delete":
            C["del"] += ch.ref_end_idx - ch.ref_start_idx
        elif ch.type == "insert":
            for j in range(ch.hyp_start_idx, ch.hyp_end_idx):
                C["ins"] += 1; C["ins_marked"] += marked(j)
        else:
            for a, j in zip(range(ch.ref_start_idx, ch.ref_end_idx), range(ch.hyp_start_idx, ch.hyp_end_idx)):
                rw, hw = ref[a], hyp[j][0]
                cls = word_class(rw); real = known(hw); mk = marked(j)
                key = f"sub_{cls}_{'realword' if real else 'nonword'}"
                C[key] += 1; C[key + "_marked"] += mk
                if not mk and real and cls == "everyday": ex["missed_real"][f"{rw}->{hw}"] += 1
                if cls != "everyday": ex["missed_rare" if not mk else "hit_rare"][f"{rw}->{hw}"] += 1
for k in sorted(C): print(k, C[k])
for k in ex: print(k, ex[k].most_common(25))
