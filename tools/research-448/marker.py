"""Spike #453: the shipped TranscriptMarker in Python, with each span's rules recorded, so variants can change the rules.

Mirrors core/src/main/kotlin/com/oneloneraven/deaftly/core/marking/TranscriptMarker.kt and AlignedWord.kt.
"""
import re

from common import LEVELS

WORD = re.compile(r"[\w']+")
CLITICS = ("'d", "'ll", "'m", "'re", "'s", "'ve")
REAL_WORD_LEVEL = 60
MARGINS = {"Tight": 1.0, "Medium": 2.0}


def is_listed(word, levels, max_level=REAL_WORD_LEVEL):
    return levels.get(word, 99) <= max_level


def is_word(word, levels):
    if any(c.isdigit() for c in word):
        return True
    clitic = next((c for c in CLITICS if word.endswith(c) and len(word) > len(c)), None)
    return is_listed(word, levels) or (clitic is not None and is_listed(word[: -len(clitic)], levels))


def align(ref, hyp):
    n, m = len(ref), len(hyp)
    cost = [[0] * (m + 1) for _ in range(n + 1)]
    for i in range(n + 1):
        cost[i][0] = i
    for j in range(m + 1):
        cost[0][j] = j
    for i in range(1, n + 1):
        for j in range(1, m + 1):
            cost[i][j] = min(cost[i - 1][j - 1] + (ref[i - 1] != hyp[j - 1]), cost[i - 1][j] + 1, cost[i][j - 1] + 1)
    steps, i, j = [], n, m
    while i > 0 or j > 0:
        if i > 0 and j > 0 and cost[i][j] == cost[i - 1][j - 1] + (ref[i - 1] != hyp[j - 1]):
            i, j = i - 1, j - 1
            steps.append((i, j))
        elif i > 0 and cost[i][j] == cost[i - 1][j] + 1:
            i -= 1
            steps.append((i, None))
        else:
            j -= 1
            steps.append((None, j))
    return steps[::-1]


def differences(ref, hyp):
    """[(first, last, said)] over ref indices; consecutive mismatches form one difference."""
    out, heard, said = [], None, []
    for r, h in align(ref, hyp):
        if r is not None and h is not None and ref[r] == hyp[h]:
            if heard:
                out.append((heard[0], heard[1], said))
            heard, said = None, []
        else:
            if r is not None:
                heard = (heard[0] if heard else r, r)
            if h is not None:
                said = said + [hyp[h]]
    if heard:
        out.append((heard[0], heard[1], said))
    return out


def merged(spans):
    """spans: [(first, last, rules)]; overlapping spans merge and pool their rules."""
    out = []
    for f, l, rules in sorted(spans, key=lambda s: s[0]):
        if out and f <= out[-1][1]:
            pf, pl, pr = out[-1]
            out[-1] = (pf, max(pl, l), pr | rules)
        else:
            out.append((f, l, set(rules)))
    return out


def mark(text, hypotheses, level, levels=LEVELS):
    """Spans as dicts with start, end, first, last (token indices) and rules ({1, 2}), as the app computes them."""
    tokens = list(WORD.finditer(text))
    heard = [t.group().lower() for t in tokens]
    top = max((h["score"] for h in hypotheses), default=None)
    best = " ".join(heard)
    unsure = [(i, i, {1}) for i, w in enumerate(heard) if not is_word(w, levels)]
    margin = MARGINS.get(level)
    for h in hypotheses:
        if not h["text"].strip() or h["text"] == best:
            continue
        if margin is not None and top is not None and h["score"] >= top - margin:
            unsure += [(f, l, {2}) for f, l, _ in differences(heard, [w for w in h["text"].split(" ") if w])]
    return [{"start": tokens[f].start(), "end": tokens[l].end(), "first": f, "last": l, "rules": r} for f, l, r in merged(unsure)]
