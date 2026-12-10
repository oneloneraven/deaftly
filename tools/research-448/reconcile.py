"""Spike #448: compare the #382 phone transcripts (fp16, before British spelling) with this run's, under the old simple
normaliser and the #448 normaliser, to separate changes in the engine from changes in scoring."""
import re

import jiwer

from common import load_meta, words
from dataset import load, shown

OLD = "../../docs/spikes/382-transcription-marking/raw/phone-1-path.log"


def parse(path):
    out, cur = {}, None
    for line in open(path):
        p = line.rstrip("\n").split("\t")
        if p[0] == "clip":
            cur = p[1]
            out[cur] = []
        elif p[0] == "utterance" and cur:
            out[cur].append(p[1])
    return {"vctk." + k.replace("~", "."): " ".join(v) for k, v in out.items()}


def simple(text):
    return re.sub(r"[^a-z' ]", " ", text.lower()).split()


if __name__ == "__main__":
    meta = load_meta()
    old = parse(OLD)
    new = {r["clip"]: shown(r) for r in load() if r["set"] == "vctk"}
    ids = [c for c in new if c in old]
    print(len(ids), "clips in both")
    for name, src in (("#382 phone, 1 path, fp16", old), ("#448 phone, as shipped", new)):
        w = [jiwer.wer([" ".join(n(meta[c]["ref"])) for c in ids], [" ".join(n(src[c])) for c in ids]) for n in (simple, words)]
        print(f"{name}: simple normaliser {w[0]:.4f}, #448 normaliser {w[1]:.4f}")
    print("identical transcripts (case-insensitive):", sum(old[c].lower() == new[c].lower() for c in ids))
