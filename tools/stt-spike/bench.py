import json, sys, time, re
import numpy as np, soundfile as sf, jiwer
from pathlib import Path

CHUNK = 1600  # 100 ms at 16 kHz
TAIL_S = float(sys.argv[2]) if len(sys.argv) > 2 else 0.5  # silence fed after the clip, before input_finished

def norm(t):
    t = t.lower().replace("’", "'")
    t = re.sub(r"[^a-z0-9' ]+", " ", t)
    return " ".join(t.split())

NCNN_OLD = {k: f"{k}_jit_trace-pnnx.ncnn" for k in ("encoder", "decoder", "joiner")}
NCNN_APP = {k: f"{k}.ncnn" for k in ("encoder", "decoder", "joiner")}

def sherpa(model, names=NCNN_OLD, root=None):
    import sherpa_ncnn
    d = Path(root) if root else Path("models") / model
    make = lambda: sherpa_ncnn.Recognizer(
        tokens=str(d / "tokens.txt"),
        encoder_param=str(d / f"{names['encoder']}.param"), encoder_bin=str(d / f"{names['encoder']}.bin"),
        decoder_param=str(d / f"{names['decoder']}.param"), decoder_bin=str(d / f"{names['decoder']}.bin"),
        joiner_param=str(d / f"{names['joiner']}.param"), joiner_bin=str(d / f"{names['joiner']}.bin"),
        num_threads=2)
    holder = {"r": make()}
    run_files = [d / "tokens.txt"] + [d / f"{n}.{e}" for n in names.values() for e in ("param", "bin")]
    def run(a):
        r = holder["r"]
        first = None
        for i in range(0, len(a), CHUNK):
            r.accept_waveform(16000, a[i:i + CHUNK])
            if first is None and r.text.strip(): first = (i + CHUNK) / 16000
        r.accept_waveform(16000, np.zeros(int(TAIL_S * 16000), dtype=np.float32))
        r.input_finished()
        t = r.text
        holder["r"] = None
        t1 = time.perf_counter(); holder["r"] = make(); run.setup_s = time.perf_counter() - t1
        return t, first
    run.files = run_files
    return run

def sherpa_onnx_engine(model, variant, nemo=False):
    import sherpa_onnx
    d = Path("models") / model
    def pick(kind):
        fs = sorted(d.glob(f"{kind}*.onnx"))
        int8 = [f for f in fs if ".int8." in f.name]
        fp32 = [f for f in fs if ".int8." not in f.name]
        if variant == "int8" and int8 and (kind != "decoder" or not fp32 or nemo): return str(int8[0])
        return str((fp32 or int8)[0])
    files = {k: pick(k) for k in ("encoder", "decoder", "joiner")}
    rec = sherpa_onnx.OnlineRecognizer.from_transducer(
        tokens=str(d / "tokens.txt"), encoder=files["encoder"], decoder=files["decoder"], joiner=files["joiner"],
        num_threads=2, provider="cpu", decoding_method="greedy_search")
    def run(a):
        st = rec.create_stream()
        first = None
        for i in range(0, len(a), CHUNK):
            st.accept_waveform(16000, a[i:i + CHUNK])
            while rec.is_ready(st): rec.decode_stream(st)
            if first is None and rec.get_result(st).strip(): first = (i + CHUNK) / 16000
        st.accept_waveform(16000, np.zeros(int(TAIL_S * 16000), dtype=np.float32))
        st.input_finished()
        while rec.is_ready(st): rec.decode_stream(st)
        return rec.get_result(st), first
    run.files = [d / "tokens.txt"] + [Path(f) for f in files.values()]
    return run

def vosk(model):
    import vosk
    vosk.SetLogLevel(-1)
    m = vosk.Model(str(Path("models") / model))
    def run(a):
        rec = vosk.KaldiRecognizer(m, 16000)
        pcm = (np.clip(a, -1, 1) * 32767).astype("<i2").tobytes()
        first, parts = None, []
        for i in range(0, len(pcm), CHUNK * 2):
            if rec.AcceptWaveform(pcm[i:i + CHUNK * 2]):
                parts.append(json.loads(rec.Result())["text"])
            elif first is None and json.loads(rec.PartialResult())["partial"]:
                first = (i // 2 + CHUNK) / 16000
        parts.append(json.loads(rec.FinalResult())["text"])
        return " ".join(p for p in parts if p), first
    return run

APP_MODEL = Path(__file__).resolve().parents[2] / "app/build/generated/speechModel/speech"
ENGINES = {
    "ncnn-librigiga-shipped": lambda: sherpa("shipped", NCNN_APP, APP_MODEL),
    "sherpa-20M-int8": lambda: sherpa("sherpa-ncnn-streaming-zipformer-20M-2023-02-17-int8"),
    "sherpa-librigiga-70M": lambda: sherpa("sherpa-ncnn-zipformer-libri-giga-70M-2023-04-04"),
    "sherpa-librigiga-70M-int8": lambda: sherpa("sherpa-ncnn-zipformer-libri-giga-70M-2023-04-04-int8"),
    "sherpa-zipformer-en": lambda: sherpa("sherpa-ncnn-streaming-zipformer-en-2023-02-13"),
    "sherpa-zipformer-20M": lambda: sherpa("sherpa-ncnn-streaming-zipformer-20M-2023-02-17"),
    "onnx-nemo-fc-80ms-int8": lambda: sherpa_onnx_engine("sherpa-onnx-nemo-streaming-fast-conformer-transducer-en-80ms-int8", "int8", True),
    "onnx-nemo-fc-480ms-int8": lambda: sherpa_onnx_engine("sherpa-onnx-nemo-streaming-fast-conformer-transducer-en-480ms-int8", "int8", True),
    "onnx-nemotron-0.6b-160ms-int8": lambda: sherpa_onnx_engine("sherpa-onnx-nemotron-speech-streaming-en-0.6b-160ms-int8-2026-04-25", "int8", True),
    "onnx-kroko-2025-08-06": lambda: sherpa_onnx_engine("sherpa-onnx-streaming-zipformer-en-kroko-2025-08-06", "int8"),
    "onnx-zipformer-2023-06-21-int8": lambda: sherpa_onnx_engine("sherpa-onnx-streaming-zipformer-en-2023-06-21", "int8"),
    "onnx-zipformer-2023-06-21-fp32": lambda: sherpa_onnx_engine("sherpa-onnx-streaming-zipformer-en-2023-06-21", "fp32"),
    "onnx-zipformer-2023-06-26-int8": lambda: sherpa_onnx_engine("sherpa-onnx-streaming-zipformer-en-2023-06-26", "int8"),
    "onnx-zipformer-2023-06-26-fp32": lambda: sherpa_onnx_engine("sherpa-onnx-streaming-zipformer-en-2023-06-26", "fp32"),
    "vosk-small-en-us": lambda: vosk("vosk-model-small-en-us-0.15"),
    "vosk-en-us-lgraph": lambda: vosk("vosk-model-en-us-0.22-lgraph"),
}

name = sys.argv[1]
tag = "" if TAIL_S == 0.5 else f"-tail{TAIL_S:g}s"
t_load = time.perf_counter(); run = ENGINES[name](); load_s = time.perf_counter() - t_load
model_bytes = sum(f.stat().st_size for f in getattr(run, "files", []))
t_start = time.perf_counter()
manifest = json.load(open("clips/manifest.json"))
conds = sorted(p.name for p in Path("clips").iterdir() if p.is_dir())
rows = []
for cond in conds:
    for c in manifest:
        a, _ = sf.read(f"clips/{cond}/{c['id']}.wav", dtype="float32")
        t0 = time.perf_counter(); hyp, first = run(a); dt = time.perf_counter() - t0 - getattr(run, "setup_s", 0)
        rows.append({"engine": name + tag, "tail_s": TAIL_S, "cond": cond, "id": c["id"], "accent": c["accent"], "ref": norm(c["text"]),
                     "hyp": norm(hyp), "first_partial_s": first, "audio_s": len(a) / 16000, "proc_s": dt, "model_bytes": model_bytes, "load_s": load_s})
    sub = [r for r in rows if r["cond"] == cond]
    print(name, cond, f"WER {jiwer.wer([r['ref'] for r in sub], [r['hyp'] for r in sub]):.3f}", flush=True)
Path("results").mkdir(exist_ok=True)
print(name, "wall-clock", round(time.perf_counter() - t_start), "s", flush=True)
json.dump(rows, open(f"results/host-{name}{tag}.json", "w"), indent=0)
