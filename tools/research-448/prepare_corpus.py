"""Spike #448: write the VCTK and EdAcc clips as 16 kHz mono 16-bit PCM for SpeechCorpusTest.

Usage: prepare_corpus.py OUT_DIR
Writes OUT_DIR/<clip>.pcm, OUT_DIR/manifest.txt (run order) and OUT_DIR/meta.jsonl (references and speaker details).
VCTK comes first so the phone/host parity check finishes early; EdAcc follows in a seeded random order, so a partial run is a random sample.
"""
import io
import json
import random
import sys
from pathlib import Path

import numpy as np
import pyarrow.parquet as pq
import soundfile as sf

SPIKE = Path(__file__).resolve().parents[1] / "stt-spike"
sys.path.insert(0, str(SPIKE))
from edacc_run import to_16k  # noqa: E402

SEED = 448


def write(path, audio):
    pcm = np.clip(np.round(audio * 32767), -32768, 32767).astype("<i2")
    path.write_bytes(pcm.tobytes())


def main(out):
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    meta, vctk, edacc = [], [], []
    texts = {m["id"]: m for m in json.load(open(SPIKE / "clips/manifest.json"))}
    for wav in sorted((SPIKE / "clips").glob("*/*.wav")):
        condition, cid = wav.parent.name, wav.stem
        audio, rate = sf.read(wav, dtype="float32")
        assert rate == 16000 and audio.ndim == 1
        clip = f"vctk.{condition}.{cid}"
        write(out / f"{clip}.pcm", audio)
        m = texts[cid]
        meta.append({"clip": clip, "set": "vctk", "condition": condition, "speaker": m["speaker"], "accent": m["accent"],
                     "gender": m["gender"], "ref": m["text"], "audio_s": len(audio) / 16000})
        vctk.append(clip)
    for parquet in sorted((SPIKE / "dl/edacc").glob("test-*.parquet")):
        f = pq.ParquetFile(parquet)
        n = 0
        for g in range(f.num_row_groups):
            for row in f.read_row_group(g).to_pylist():
                sid = f"{parquet.stem}-{n}"
                n += 1
                if row["text"].startswith("IGNORE_TIME_SEGMENT"):
                    continue
                audio, rate = sf.read(io.BytesIO(row["audio"]["bytes"]), dtype="float32")
                a = to_16k(audio, rate)
                clip = f"edacc.{sid}"
                write(out / f"{clip}.pcm", a)
                meta.append({"clip": clip, "set": "edacc", "condition": "conversation", "speaker": row["speaker"],
                             "accent": row["accent"], "ref": row["text"], "audio_s": len(a) / 16000})
                edacc.append(clip)
    random.Random(SEED).shuffle(edacc)
    (out / "manifest.txt").write_text("\n".join(vctk + edacc) + "\n")
    with open(out / "meta.jsonl", "w") as fh:
        for m in meta:
            fh.write(json.dumps(m) + "\n")
    print(f"vctk {len(vctk)} edacc {len(edacc)}")


if __name__ == "__main__":
    main(sys.argv[1])
