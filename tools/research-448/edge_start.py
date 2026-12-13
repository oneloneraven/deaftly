"""Spike #487: does the shipped model lose a clip's first word only when speech starts at the very first sample?

Decodes EdAcc development clips on the laptop with sherpa-ncnn's greedy search (the app's shipped model) with 0, 0.5 and
1.0 s of silence before the speech, and scores each against the verbatim reference.
"""
import json
import random
import sys
from pathlib import Path

import numpy as np

import corr
from grammar_score import ref_tokens, tokens

ROOT = Path(__file__).resolve().parents[2]
MODEL = ROOT / "app/build/generated/speechModel/speech"
CHUNK = 1600
LEADS = (0.0, 0.5, 1.0)


def recogniser():
    import sherpa_ncnn
    names = {k: f"{k}.ncnn" for k in ("encoder", "decoder", "joiner")}
    return sherpa_ncnn.Recognizer(
        tokens=str(MODEL / "tokens.txt"),
        **{f"{k}_{e}": str(MODEL / f"{v}.{e}") for k, v in names.items() for e in ("param", "bin")},
        num_threads=2)


def decode(audio, lead):
    r = recogniser()
    a = np.concatenate([np.zeros(int(lead * 16000), dtype=np.float32), audio, np.zeros(16000, dtype=np.float32)])
    for i in range(0, len(a), CHUNK):
        r.accept_waveform(16000, a[i:i + CHUNK])
    r.input_finished()
    return [t for t, _, _ in tokens(r.text)]


def main():
    rows = {r["clip"]: r for r in corr.sets()["edacc_dev"]()}
    segs = corr.cached("edacc_dev")
    lost = sorted({s["clip"] for s in segs for c in s["cands"]
                   if c["f"]["from_hyps"] and c["f"]["ins"] and c["f"]["at_start"] and c["edit"][0] == 0 and c["delta"] < 0})
    rest = sorted({s["clip"] for s in segs} - set(lost))
    random.Random(487).shuffle(rest)
    sample = [(c, "lost") for c in lost] + [(c, "control") for c in rest[:200]]
    out = []
    for n, (clip, group) in enumerate(sample):
        audio = np.frombuffer((corr.WORK / "corpus" / f"{clip}.pcm").read_bytes(), dtype="<i2").astype(np.float32) / 32768
        ref = ref_tokens(rows[clip]["ref"])
        phone = [t for m in rows[clip]["messages"] for t, _, _ in tokens(m["text"])]
        res = {"clip": clip, "group": group, "ref_words": len(ref), "phone_errors": corr.errors(ref, phone),
               "ref_first": ref[:3], "phone_first": phone[:3]}
        for lead in LEADS:
            hyp = decode(audio, lead)
            res[f"errors_{lead}"] = corr.errors(ref, hyp)
            res[f"first_{lead}"] = hyp[:3]
        out.append(res)
        if n % 50 == 0:
            print(n, len(sample), flush=True)
    (corr.WORK / "487").mkdir(exist_ok=True)
    json.dump(out, open(corr.WORK / "487" / "edge-start.json", "w"), indent=1)
    for group in ("lost", "control"):
        g = [r for r in out if r["group"] == group]
        words = sum(r["ref_words"] for r in g)
        cells = ", ".join(f"lead {lead}s {sum(r[f'errors_{lead}'] for r in g)} errors "
                          f"({100 * sum(r[f'errors_{lead}'] for r in g) / words:.2f}%), first word right "
                          f"{sum(r[f'first_{lead}'][:1] == r['ref_first'][:1] != [] for r in g)}"
                          for lead in LEADS)
        print(f"{group}: {len(g)} clips, {words} words; phone {sum(r['phone_errors'] for r in g)} errors; {cells}")


if __name__ == "__main__":
    main()
