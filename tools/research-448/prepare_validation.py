"""Spike #455: write the EdAcc validation split as 16 kHz mono 16-bit PCM for SpeechCorpusTest.

Usage: prepare_validation.py OUT_DIR
Writes OUT_DIR/<clip>.pcm, OUT_DIR/manifest.txt (seeded random order, so a partial run is a random sample) and OUT_DIR/meta.jsonl.
"""
import io
import json
import random
import sys
from pathlib import Path

import pyarrow.parquet as pq
import soundfile as sf

from prepare_corpus import SPIKE, to_16k, write

SEED = 455


def main(out):
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    meta, clips = [], []
    for parquet in sorted((SPIKE / "dl/edacc").glob("validation-*.parquet")):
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
                clip = f"edaccval.{sid}"
                write(out / f"{clip}.pcm", a)
                meta.append({"clip": clip, "set": "edaccval", "condition": "conversation", "speaker": row["speaker"],
                             "accent": row["accent"], "ref": row["text"], "audio_s": len(a) / 16000})
                clips.append(clip)
    random.Random(SEED).shuffle(clips)
    (out / "manifest.txt").write_text("\n".join(clips) + "\n")
    with open(out / "meta.jsonl", "w") as fh:
        for m in meta:
            fh.write(json.dumps(m) + "\n")
    print(f"edaccval {len(clips)}, {sum(m['audio_s'] for m in meta) / 3600:.1f} h")


if __name__ == "__main__":
    main(sys.argv[1])
