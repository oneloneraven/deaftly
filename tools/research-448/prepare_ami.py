"""Spike #481: write AMI headset segments as 16 kHz mono 16-bit PCM for SpeechCorpusTest, as training data.

Usage: prepare_ami.py PARQUET_DIR OUT_DIR
Writes OUT_DIR/<clip>.pcm, OUT_DIR/manifest.txt (seeded random order, so a partial run is a random sample) and OUT_DIR/meta.jsonl.
"""
import io
import json
import random
import sys
from pathlib import Path

import numpy as np
import pyarrow.parquet as pq
import soundfile as sf

from prepare_corpus import to_16k, write

SEED = 481


def main(src, out):
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    meta, clips = [], []
    for parquet in sorted(Path(src).glob("train-*.parquet")):
        f = pq.ParquetFile(parquet)
        for g in range(f.num_row_groups):
            for row in f.read_row_group(g).to_pylist():
                if not row["text"].strip():
                    continue
                a = row["audio"]
                if a.get("bytes"):
                    audio, rate = sf.read(io.BytesIO(a["bytes"]), dtype="float32")
                else:
                    audio, rate = np.asarray(a["array"], dtype="float32"), a["sampling_rate"]
                audio = to_16k(audio, rate)
                clip = f"ami.{row['audio_id']}"
                write(out / f"{clip}.pcm", audio)
                meta.append({"clip": clip, "set": "ami", "condition": "meeting", "meeting": row["meeting_id"],
                             "speaker": row["speaker_id"], "ref": row["text"], "audio_s": len(audio) / 16000})
                clips.append(clip)
    random.Random(SEED).shuffle(clips)
    (out / "manifest.txt").write_text("\n".join(clips) + "\n")
    with open(out / "meta.jsonl", "w") as fh:
        for m in meta:
            fh.write(json.dumps(m) + "\n")
    print(f"ami {len(clips)} clips, {sum(m['audio_s'] for m in meta) / 3600:.1f} h, "
          f"{len({m['meeting'] for m in meta})} meetings")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
