import json, sys
from collections import Counter, defaultdict
from pathlib import Path

import jiwer
from metaphone import doublemetaphone

HERE = Path(__file__).parent
WORDS = {w for w in (HERE / "words-en_GB.txt").read_text().split() if w.isascii()}
TIER = json.load(open(HERE / "tiers.json"))
POOL = {w for w, t in TIER.items() if t <= 70 and w.isalpha()}
RANK = __import__("os").environ.get("RANK", "sound")
CODES = defaultdict(set)
for w in POOL:
    for c in doublemetaphone(w):
        if c:
            CODES[c].add(w)


def lev(a, b):
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        cur = [i]
        for j, cb in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (ca != cb)))
        prev = cur
    return prev[-1]


def flagged(word):
    return word not in WORDS


def suggest(word, alts=(), n=3):
    out = [a for a in alts if a != word and a in WORDS]
    codes = {c for c in doublemetaphone(word) if c}
    sound = {w for c in codes for w in CODES[c]}
    near = sound | {w for w in POOL if abs(len(w) - len(word)) <= 2 and lev(w, word) <= 2} if len(word) > 2 else sound
    keys = {
        "old": lambda w: (w not in sound, lev(w, word), len(w)),
        "sound": lambda w: (w not in sound, TIER[w], lev(w, word)),
        "tier": lambda w: (TIER[w], w not in sound, lev(w, word)),
        "blend": lambda w: (TIER[w] / 10 + lev(w, word) - 2 * (w in sound)),
    }
    ranked = sorted(near - {word}, key=keys[RANK])
    for w in ranked:
        if w not in out:
            out.append(w)
    return out[:n]


def score(rows, alts_for=lambda r, i: ()):
    stats = Counter()
    misses, hits, falses, sugmiss = [], [], Counter(), []
    for r in rows:
        ref, hyp = r["ref"], r["hyp"]
        if not hyp.strip():
            continue
        out = jiwer.process_words(ref, hyp)
        rw, hw = out.references[0], out.hypotheses[0]
        for ch in out.alignments[0]:
            hs = list(range(ch.hyp_start_idx, ch.hyp_end_idx))
            if ch.type == "equal":
                for i in hs:
                    stats["correct words"] += 1
                    if flagged(hw[i]):
                        stats["correct but flagged"] += 1
                        falses[hw[i]] += 1
            elif ch.type in ("substitute", "insert"):
                stats["error spans"] += 1
                if any(flagged(hw[i]) for i in hs):
                    stats["error spans flagged"] += 1
                    hits.append((" ".join(hw[i] for i in hs), " ".join(rw[ch.ref_start_idx:ch.ref_end_idx])))
                else:
                    misses.append((" ".join(hw[i] for i in hs), " ".join(rw[ch.ref_start_idx:ch.ref_end_idx])))
                if ch.type == "substitute":
                    for k, i in enumerate(hs):
                        if not flagged(hw[i]):
                            continue
                        stats["flagged substitutions"] += 1
                        target = rw[ch.ref_start_idx + k] if ch.ref_start_idx + k < ch.ref_end_idx else None
                        sug = suggest(hw[i], alts_for(r, i))
                        if target in sug:
                            stats["right word in top 3"] += 1
                        else:
                            sugmiss.append((hw[i], target, sug))
            else:
                stats["deleted words (not flaggable)"] += ch.ref_end_idx - ch.ref_start_idx
    return stats, hits, misses, falses, sugmiss


def report(name, rows, alts_for=lambda r, i: ()):
    stats, hits, misses, falses, sugmiss = score(rows, alts_for)
    print(f"== {name}")
    for k, v in stats.items():
        print(f"  {k}: {v}")
    print("  caught:", "; ".join(f"{h} ({r})" for h, r in hits[:40]))
    print("  missed:", "; ".join(f"{h} ({r})" for h, r in misses[:40]))
    print("  wrongly flagged:", ", ".join(f"{w}x{c}" for w, c in falses.most_common(40)))
    print("  suggestion misses:", "; ".join(f"{h}->{t} got {s}" for h, t, s in sugmiss[:30]))


if __name__ == "__main__":
    cases = json.load(open(HERE / "cases.json"))
    rows = [{"ref": c["ref"], "hyp": c["best"], "alts": c["alts"]} for c in cases]

    def from_alts(r, i):
        return [a.split()[i] for a in r["alts"] if len(a.split()) == len(r["hyp"].split())]

    report("#382 live messages", rows, from_alts)
    for f in sys.argv[1:]:
        data = json.load(open(f))
        report(f"#383 {Path(f).stem}", data)
