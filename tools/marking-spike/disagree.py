import json, re, sys
from collections import Counter
from pathlib import Path

import jiwer

sys.path.insert(0, str(Path(__file__).parent))
import spell

CLIPS = Path(__file__).parent.parent / "stt-spike" / "clips"
REF = {m["id"]: m["text"] for m in json.load(open(CLIPS / "manifest.json"))}
MARGINS = [0.5, 1, 2, 3, 5, 99]


def norm(t):
    t = t.lower().replace("’", "'")
    return " ".join(re.sub(r"[^a-z0-9' ]+", " ", t).split())


def variant(h, r):
    return h != r and (h.replace("or", "our") == r or h.replace("iz", "is") == r or (h, r) == ("sizable", "sizeable"))


def parse(path):
    clips, cur, nb = [], None, []
    for line in open(path):
        f = line.rstrip("\n").split("\t")
        if f[0] == "clip":
            cur = {"name": f[1], "utts": []}
            clips.append(cur)
        elif f[0] == "nbest":
            nb.append((float(f[1]), norm(f[2])))
        elif f[0] == "utterance":
            cur["utts"].append((norm(f[1]), nb))
            nb = []
    return [c for c in clips if "~" in c["name"]]


def disagree(best, nbest, margin):
    words = best.split()
    flags = [False] * len(words)
    if not nbest or not words:
        return flags
    top = max(s for s, _ in nbest)
    for s, alt in nbest:
        if s < top - margin or alt == best or not alt:
            continue
        for ch in jiwer.process_words(best, alt).alignments[0]:
            if ch.type in ("substitute", "delete"):
                for i in range(ch.ref_start_idx, ch.ref_end_idx):
                    flags[i] = True
    return flags


def main(path):
    clips = parse(path)
    print(f"clips {len(clips)}")
    for margin in MARGINS:
        for mode in ("disagree", "disagree+wordlist"):
            c = Counter()
            for clip in clips:
                ref = norm(REF[clip["name"].split("~", 1)[1]])
                hyp_words, flags = [], []
                for best, nbest in clip["utts"]:
                    w = best.split()
                    f = disagree(best, nbest, margin)
                    if mode != "disagree":
                        f = [a or spell.flagged(x) for a, x in zip(f, w)]
                    hyp_words += w
                    flags += f
                if not hyp_words:
                    continue
                out = jiwer.process_words(ref, " ".join(hyp_words))
                rw = out.references[0]
                for ch in out.alignments[0]:
                    hs = range(ch.hyp_start_idx, ch.hyp_end_idx)
                    rs = rw[ch.ref_start_idx:ch.ref_end_idx]
                    if ch.type == "equal":
                        c["correct"] += len(hs)
                        c["correct flagged"] += sum(flags[i] for i in hs)
                    elif ch.type == "delete":
                        c["deleted"] += 1
                    elif len(hs) == len(rs) and all(variant(hyp_words[i], r) for i, r in zip(hs, rs)):
                        c["us spelling"] += 1
                    else:
                        c["errors"] += 1
                        c["errors flagged"] += any(flags[i] for i in hs)
            print(f"margin {margin:>4} {mode:18} errors caught {c['errors flagged']}/{c['errors']} ({100*c['errors flagged']/c['errors']:.0f}%)"
                  f"  correct words flagged {c['correct flagged']}/{c['correct']} ({100*c['correct flagged']/c['correct']:.1f}%)")


if __name__ == "__main__":
    main(sys.argv[1])
