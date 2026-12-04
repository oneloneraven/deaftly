"""Spike #398: how often rare-word-as-phrase marking catches errors and marks correct words.

Usage: phrase_eval.py RESULTS.json [RESULTS.json ...]
Each results file is a list of {"ref", "hyp"} rows, as bench.py and edacc_run.py write them.
"""
import itertools
import json
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import phrases as P  # noqa: E402

RARE_LEVELS = (35, 50)
COMMON_LEVEL = 20
BUDGETS = (0.5, 1.0)
MARGINS = (1.0, 2.0, 3.0)
# Each extra word costs the LM a factor of its probability; speech recognisers offset that with a per-word bonus.
BONUSES = (0.0, 1.0, 2.0)


def align(a, b):
    n, m = len(a), len(b)
    c = [[0] * (m + 1) for _ in range(n + 1)]
    for i in range(n + 1):
        c[i][0] = i
    for j in range(m + 1):
        c[0][j] = j
    for i in range(1, n + 1):
        for j in range(1, m + 1):
            c[i][j] = min(c[i - 1][j - 1] + (a[i - 1] != b[j - 1]), c[i - 1][j] + 1, c[i][j - 1] + 1)
    i, j, out = n, m, []
    while i or j:
        if i and j and c[i][j] == c[i - 1][j - 1] + (a[i - 1] != b[j - 1]):
            out.append((i - 1, j - 1))
            i -= 1
            j -= 1
        elif i and c[i][j] == c[i - 1][j] + 1:
            out.append((i - 1, None))
            i -= 1
        else:
            out.append((None, j - 1))
            j -= 1
    return out[::-1]


def main(paths):
    prons, levels = P.load_prons(), P.load_levels()
    t = time.perf_counter()
    lm = P.Ngrams()
    print(f"LM loaded in {time.perf_counter() - t:.0f}s", file=sys.stderr)
    matcher = P.Matcher(prons, levels, COMMON_LEVEL)
    cache = {}

    def candidates(word):
        if word not in cache:
            best = {}
            for pron in prons.get(word, []):
                for phrase, cost in matcher.phrases(pron, max(BUDGETS)).items():
                    best[phrase] = min(cost, best.get(phrase, 9.0))
            cache[word] = best
        return cache[word]

    rows = [r for p in paths for r in json.load(open(p))]
    words_total = 0
    seen = []  # (level, correct, ref_span, [(phrase, cost, gain)])
    search_ms = []
    phrase_errors = []
    for row in rows:
        ref, hyp = P_norm(row["ref"]), P_norm(row["hyp"])
        words_total += len(hyp)
        pairs = align(ref, hyp)
        right = {j for i, j in pairs if i is not None and j is not None and ref[i] == hyp[j]}
        for j, w in enumerate(hyp):
            level = levels.get(w)
            if level is None or level < min(RARE_LEVELS) or w not in prons or w in FILLERS:
                continue
            t = time.perf_counter()
            found = candidates(w)
            base = lm.sentence(hyp)
            scored = [(ph, c, lm.sentence(hyp[:j] + list(ph) + hyp[j + 1:]) - base) for ph, c in found.items()]
            search_ms.append((time.perf_counter() - t) * 1000)
            ref_span = " ".join(ref[i] for i, jj in pairs if i is not None and (jj == j or (jj is None and near(pairs, i, j))))
            ri = next((i for i, jj in pairs if jj == j and i is not None), None)
            truth = None if j in right or ri is None else oracle(prons, levels, w, ref, ri, max(BUDGETS))
            if truth:
                ranked = sorted(scored, key=lambda s: -(s[2] + s[1] * 0))
                rank = next((k for k, s in enumerate(ranked) if s[0] == truth[0]), None)
                gain = next((s[2] for s in scored if s[0] == truth[0]), None)
                phrase_errors.append((w, " ".join(truth[0]), round(truth[1], 1), rank, None if gain is None else round(gain, 1), row["hyp"]))
            seen.append((w, level, j in right, ref_span, scored, row["hyp"], row["ref"]))

    print(f"rows {len(rows)}, words {words_total}, rare-word occurrences {len(seen)}, errors among them {sum(not s[2] for s in seen)}")
    print(f"search+score per rare word: median {sorted(search_ms)[len(search_ms) // 2]:.0f} ms, max {max(search_ms):.0f} ms" if search_ms else "")
    print("rare budget margin bonus | marked | false marks | false mark rate (all words) | caught errors | right phrase offered")
    for rare, budget, margin, bonus in itertools.product(RARE_LEVELS, BUDGETS, MARGINS, BONUSES):
        marked = false = caught = right_phrase = 0
        for w, level, correct, ref_span, scored, _, _ in seen:
            if level < rare:
                continue
            hits = sorted([s for s in scored if s[1] <= budget and s[2] + bonus * (len(s[0]) - 1) >= margin], key=lambda s: -s[2])
            if not hits:
                continue
            marked += 1
            if correct:
                false += 1
            else:
                caught += 1
                right_phrase += any(" ".join(h[0]) in ref_span for h in hits[:3])
        print(f"{rare:>4} {budget:>6} {margin:>6} {bonus:>5} | {marked:>6} | {false:>11} | {false / max(words_total, 1):>8.3%} | {caught:>13} | {right_phrase:>8}")
    print(f"oracle: rare-word errors whose reference is a sound-alike phrase of common words: {len(phrase_errors)}")
    for e in phrase_errors:
        print("  ", e)
    if "-v" in sys.argv:
        for w, level, correct, ref_span, scored, h, r in seen:
            hits = sorted([s for s in scored if s[1] <= 1.0 and s[2] >= 1.0], key=lambda s: -s[2])[:3]
            if hits:
                print(("OK " if correct else "ERR"), w, level, "|", [(" ".join(p), round(c, 1), round(g, 1)) for p, c, g in hits], "| ref:", r, "| hyp:", h)


def near(pairs, i, j):
    k = [n for n, (a, _) in enumerate(pairs) if a == i][0]
    return any(b == j for _, b in pairs[max(0, k - 2):k + 3])


FILLERS = {"um", "uh", "ah", "oh", "er", "erm", "hmm", "mm", "mhm", "eh"}
SAME = {"ok": "okay"}


def P_norm(text):
    import re

    text = re.sub(r"<[^>]*>", " ", text.lower().replace("’", "'"))
    words = re.sub(r"[^a-z0-9' ]+", " ", text).split()
    return [SAME.get(w, w) for w in words if w not in FILLERS]


def oracle(prons, levels, rare, ref, i, budget):
    """The reference phrase of 2 or 3 common words at ref[i] that sounds like the rare word, if any."""
    best = None
    for start in range(max(0, i - 2), i + 1):
        for n in (2, 3):
            words = ref[start:start + n]
            if len(words) < n or start > i or start + n <= i or any(w not in prons or levels.get(w, 99) > 20 for w in words):
                continue
            for target in prons[rare]:
                joined = [p for w in words for p in prons[w][0]]
                cost = P.distance(joined, target)
                if cost <= budget and (best is None or cost < best[1]):
                    best = (tuple(words), cost)
    return best


if __name__ == "__main__":
    main([a for a in sys.argv[1:] if not a.startswith("-")])
