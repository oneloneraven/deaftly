"""Spike #466: scoring that keeps apostrophes and counts marks on fillers (docs/spikes/466-grammar-check/plan.md, step 0).

Marks are character spans in a message's shown text. A shown word is wrong if the alignment with the reference
substitutes or inserts it; fillers are never wrong, so a mark on one is always a false alarm.
"""
import re

import jiwer

from common import CONTRACTIONS, FILLERS, SAME, SPELLING, cluster_bootstrap, fold

TOKEN = re.compile(r"[a-z0-9']+")


def norm(word):
    """One shown or reference word as scoring tokens. Keeps "teachers'" and "teacher's"; expands other contractions."""
    w = word.lstrip("'")
    if w.endswith("'") and not w.endswith("s'"):
        w = w.rstrip("'")
    if not w:
        return []
    w = SAME.get(w, w)
    w = CONTRACTIONS.get(w, w)
    return [SPELLING.get(p, p) for p in w.split()]


def tokens(text):
    """(token, character start, character end) for each scoring token of the text, spans in the original text."""
    t = fold(text).lower().replace("’", "'")
    out = []
    for m in TOKEN.finditer(t):
        for p in norm(m.group()):
            out.append((p, m.start(), m.end()))
    return out


def ref_tokens(text):
    t = re.sub(r"<[^>]*>", " ", fold(text).lower().replace("’", "'"))
    return [p for m in TOKEN.finditer(t) for p in norm(m.group())]


def counts(row, marks_of):
    """marks_of(message) gives [(start, end, fix or None)]. Returns the per-row counts the measures are built from.
    A fix is right if it equals the reference words aligned to every word the mark covers, not only the wrong ones."""
    ref = ref_tokens(row["ref"])
    hyp, owner = [], []
    marks = []
    for mi, m in enumerate(row["messages"]):
        base = len(hyp)
        toks = tokens(m["text"])
        hyp += [t for t, _, _ in toks]
        for s, e, fix in marks_of(m):
            idx = {base + i for i, (_, a, b) in enumerate(toks) if a < e and b > s}
            marks.append((idx, fix))
    wrong, truth = set(), {}
    if ref and hyp:
        for ch in jiwer.process_words(" ".join(ref), " ".join(hyp)).alignments[0]:
            if ch.type == "equal":
                for k, j in enumerate(range(ch.hyp_start_idx, ch.hyp_end_idx)):
                    truth[j] = ref[ch.ref_start_idx + k]
            elif ch.type == "substitute":
                for k, j in enumerate(range(ch.hyp_start_idx, ch.hyp_end_idx)):
                    wrong.add(j)
                    truth[j] = ref[ch.ref_start_idx + k]
            elif ch.type == "insert":
                for j in range(ch.hyp_start_idx, ch.hyp_end_idx):
                    wrong.add(j)
                    truth[j] = ""
    elif hyp:
        wrong = set(range(len(hyp)))
    wrong = {j for j in wrong if hyp[j] not in FILLERS}
    marked = set()
    c = {"words": len(hyp), "wrong": len(wrong), "marks": len(marks), "marks_on_wrong": 0, "fix_right": 0, "fixable": 0}
    for idx, fix in marks:
        marked |= idx
        hit = idx & wrong
        c["marks_on_wrong"] += bool(hit)
        if hit and fix is not None:
            c["fixable"] += 1
            want = " ".join(t for t in (truth.get(j, "") for j in sorted(idx)) if t)
            c["fix_right"] += " ".join(t for t, _, _ in tokens(fix)) == want
    c["wrong_marked"] = len(marked & wrong)
    c["right_marked"] = len(marked - wrong)
    return c


def rates(cs):
    s = {k: sum(c[k] for c in cs) for k in cs[0]}
    return {"false_alarm": s["right_marked"] / max(s["words"] - s["wrong"], 1), "errors_marked": s["wrong_marked"] / max(s["wrong"], 1),
            "precision": s["marks_on_wrong"] / max(s["marks"], 1), "marks": s["marks"],
            "fix_right": s["fix_right"] / max(s["fixable"], 1), "fixable": s["fixable"], "words": s["words"], "wrong": s["wrong"]}


def compare(rows, base, new):
    """Variant minus base for both measures, with 95% cluster bootstrap intervals. base and new are per-row counts."""
    items = list(zip(base, new))
    clusters = [r["cluster"] for r in rows]

    def diff(sample, num, den):
        b = sum(x[0][num] for x in sample) / max(sum(x[0][den] if isinstance(den, str) else x[0]["words"] - x[0]["wrong"] for x in sample), 1)
        n = sum(x[1][num] for x in sample) / max(sum(x[1][den] if isinstance(den, str) else x[1]["words"] - x[1]["wrong"] for x in sample), 1)
        return n - b

    out = {"base": rates(base), "new": rates(new)}
    for name, num, den in (("false_alarm", "right_marked", None), ("errors_marked", "wrong_marked", "wrong")):
        out[f"{name}_diff"] = diff(items, num, den)
        out[f"{name}_ci"] = cluster_bootstrap(items, clusters, lambda s, num=num, den=den: diff(s, num, den))
    return out
