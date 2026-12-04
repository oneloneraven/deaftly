"""Spike #398: transcribe EdAcc test segments with the shipped speech model.

Usage: edacc_run.py PARQUET OUT.json
Writes a list of {"id", "speaker", "accent", "ref", "hyp", "audio_s"} rows, like bench.py's results.
"""
import io
import json
import sys
from pathlib import Path

import numpy as np
import pyarrow.parquet as pq
import soundfile as sf

CHUNK = 1600
TAIL_S = 2.0
MODEL = Path(__file__).resolve().parents[2] / "app/build/generated/speechModel/speech"


def recogniser():
    import sherpa_ncnn

    files = {k: (str(MODEL / f"{k}.ncnn.param"), str(MODEL / f"{k}.ncnn.bin")) for k in ("encoder", "decoder", "joiner")}
    return sherpa_ncnn.Recognizer(
        tokens=str(MODEL / "tokens.txt"),
        encoder_param=files["encoder"][0], encoder_bin=files["encoder"][1],
        decoder_param=files["decoder"][0], decoder_bin=files["decoder"][1],
        joiner_param=files["joiner"][0], joiner_bin=files["joiner"][1],
        num_threads=1)


def to_16k(audio, rate):
    if audio.ndim > 1:
        audio = audio.mean(axis=1)
    if rate == 16000:
        return audio.astype(np.float32)
    from math import gcd

    from scipy.signal import resample_poly

    g = gcd(rate, 16000)
    return resample_poly(audio, 16000 // g, rate // g).astype(np.float32)


def main(parquet, out):
    done = json.load(open(out)) if Path(out).exists() else []
    skip = {r["id"] for r in done}
    f = pq.ParquetFile(parquet)
    n = 0
    for g in range(f.num_row_groups):
        for row in f.read_row_group(g).to_pylist():
            sid = f"{Path(parquet).stem}-{n}"
            n += 1
            if sid in skip or row["text"].startswith("IGNORE_TIME_SEGMENT"):
                continue
            audio, rate = sf.read(io.BytesIO(row["audio"]["bytes"]), dtype="float32")
            a = to_16k(audio, rate)
            r = recogniser()
            for i in range(0, len(a), CHUNK):
                r.accept_waveform(16000, a[i:i + CHUNK])
            r.accept_waveform(16000, np.zeros(int(TAIL_S * 16000), dtype=np.float32))
            r.input_finished()
            done.append({"id": sid, "speaker": row["speaker"], "accent": row["accent"], "ref": row["text"], "hyp": r.text, "audio_s": len(a) / 16000})
            if len(done) % 50 == 0:
                json.dump(done, open(out, "w"))
    json.dump(done, open(out, "w"))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
