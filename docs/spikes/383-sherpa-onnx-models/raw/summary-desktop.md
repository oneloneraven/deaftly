## Desktop results: sherpa-onnx streaming models against the shipped sherpa-ncnn model

Desktop stage of [#383](https://github.com/oneloneraven/deaftly/issues/383). Same 120 clips (rebuilt from `docs/spikes/285-speech-to-text/raw/clips-manifest.json`; the rebuilt manifest is identical), same six DEMAND noise conditions (fixed seed 285), and same scoring as #285 and #287. Per-engine transcripts are in `host-*.json` alongside this file. Raw numbers in this file come from `tools/stt-spike/analyse.py`.

### Set-up

- **Machine:** Intel Core i7-1185G7 (4 cores, 8 threads), Linux x86_64, 14 GiB RAM. Every engine used 2 threads, greedy search, CPU provider, 100 ms chunks, a fresh recogniser (ncnn) or stream (ONNX) per clip.
- **Packages:** sherpa-onnx 2.0.3 and sherpa-ncnn 2.1.15 (PyPI), Python 3.12 (uv-managed) in `tools/stt-spike/.venv`.
- **Baseline:** the files the app ships, from `app/build/generated/speechModel/speech/` (sherpa-ncnn libri-giga 70M, fp16 weights).
- **Harness check:** the baseline reproduces the #287 desktop figure for all six noisy conditions exactly (5.4%), and café 5 dB is 7.0% against 6.8% in #287. The sherpa-onnx export of the same libri-giga model (`streaming-zipformer-en-2023-06-21`, fp32) gives the same WER as the ncnn baseline in clean audio and across all noisy conditions (6.1% and 5.4%).
- **Two tail lengths.** The harness feeds silence after the clip, then `input_finished`. The #285 and #287 harness used 0.5 s. With 0.5 s some engines cut off the last word or two (for example "compell" for "compelling"), which is why the desktop clean figure for the baseline (6.1%) is worse than its phone figure (4.2%). Every engine was run with the specified 0.5 s. Six were re-run with 2.0 s of trailing silence (rows suffixed `-tail2s`) to separate that truncation from real accuracy. The 2.0 s run takes the baseline's clean WER to 4.1%, close to the phone's 4.2%. Use the 2.0 s rows for comparing accuracy between engines; use the 0.5 s rows only for comparison with #285 and #287 desktop numbers. The 0.6B model was not re-run with 2.0 s (it takes about 41 minutes per pass, and its clean WER was already 2.1%).
- **Duplicate IDs:** the committed manifest has three clip IDs that appear twice (`Irish-p288-097`, `Irish-p266-096`, `NorthernIrish-p351-258`), so there are 117 distinct audio files and 120 scored rows per condition, as in #285 and #287.
- **Noise channel:** DEMAND's 16 kHz archives hold 16 channels per scene. The earlier spikes do not record which channel `noise/{NAME}.wav` came from; this run used `ch01` of each. The baseline's agreement with #287 suggests this is close, but it is not confirmed identical.

### Caution: the NVIDIA models were trained on VCTK

The model card for NVIDIA's `nemotron-speech-streaming-en-0.6b` lists VCTK among its training sets, and the card for NVIDIA's earlier streaming FastConformer (`stt_en_fastconformer_hybrid_large_streaming_multi`) does too. Our test clips are VCTK. The NeMo-based rows (80 ms, 480 ms, 0.6B) may therefore be scoring on data the model has seen, and their clean and noisy figures can be flattered. Whether the two sherpa-onnx FastConformer exports (80 ms, 480 ms) come from that NVIDIA model is not stated in their archives or on their Hugging Face page. The libri-giga model (LibriSpeech and GigaSpeech) and Kroko (not stated) have no known VCTK overlap. Treat the NeMo rows as an upper bound until they are scored on the real recordings.

### Models: who trained them, what on, which licence

| Engine | Trained by | Training data | Licence | Source |
|---|---|---|---|---|
| ncnn libri-giga 70M (shipped baseline) | k2-fsa / icefall recipe; checkpoint from marcoyang on Hugging Face | LibriSpeech and GigaSpeech (per #287) | Apache-2.0 (per #287) | #287 |
| `streaming-zipformer-en-2023-06-21` | Same model as the baseline: ONNX export of `marcoyang/icefall-libri-giga-pruned-transducer-stateless7-streaming-2023-04-04`, icefall PR 984. Trainer not named. | Not stated in the archive README (the name says libri-giga; #287 gives LibriSpeech and GigaSpeech) | Apache-2.0 (archive README) | archive `README.md` |
| `streaming-zipformer-en-2023-06-26` | Torchscript model from `Zengwei/icefall-asr-librispeech-streaming-zipformer-2023-05-17`, icefall PR 1058. Trainer not named. | Not stated (the upstream repository name says LibriSpeech) | Apache-2.0 (archive README) | archive `README.md` |
| `streaming-zipformer-en-kroko-2025-08-06` | Not stated. Archive README only says "See license at https://huggingface.co/Banafo/Kroko-ASR". Banafo's page describes Kroko as a separate project built on sherpa-onnx. | Not stated | The Banafo page says community models are CC-BY-SA; the sherpa-onnx archive itself names no licence. Commercial models are licensed separately. | archive `README.md`; huggingface.co/Banafo/Kroko-ASR |
| `nemo-streaming-fast-conformer-transducer-en-80ms-int8` and `-480ms-int8` | Not stated. The archives have no README and the Hugging Face page has no model card. | Not stated | Not stated | archive contents; Hugging Face page |
| `nemotron-speech-streaming-en-0.6b-160ms-int8-2026-04-25` | NVIDIA (archive README: "This model is from https://huggingface.co/nvidia/nemotron-speech-streaming-en-0.6b"; chunk size 160 ms for the ONNX export) | Per NVIDIA's card: about 530k hours, including NVIDIA's Riva ASRSet (about 250k hours), the English part of Granary, YouTube-Commons, YODAS2, LibriLight, Mosel, LibriSpeech, Fisher, Switchboard, WSJ, VCTK, Mozilla Common Voice, People's Speech, AMI and others | NVIDIA Open Model License Agreement (per NVIDIA's card) | archive `README.md`; huggingface.co/nvidia/nemotron-speech-streaming-en-0.6b |

Model-card details above were read from the Hugging Face pages on 3 December 2026; they are not in the archives. The Kroko and NeMo-export entries stay "not stated" rather than inferred. Screening under ADR-0002 (NVIDIA, Banafo, Microsoft's ONNX Runtime and so on) has not been done in this stage.

### Headline

Word error rate, 120 clips per condition. "0.5 s" is the specified tail; "2.0 s" is the tail re-run.

| Engine | Clean 0.5 s | Café 5 dB 0.5 s | All noisy 0.5 s | Clean 2.0 s | Café 5 dB 2.0 s | All noisy 2.0 s | RTF (0.5 s run) | First words, median / p95 | Model on disk |
|---|---|---|---|---|---|---|---|---|---|
| ncnn libri-giga (shipped baseline) | 6.1% | 7.0% | 5.4% | 4.1% | 6.8% | 5.0% | 0.075 | 1.13 / 1.70 s | 141 MB |
| onnx zipformer 2023-06-21 (same model as baseline), fp32 | 6.1% | 7.0% | 5.4% | not run | not run | not run | 0.073 | 1.13 / 1.70 s | 357 MB |
| onnx zipformer 2023-06-21, int8 | 6.1% | 7.0% | 5.7% | 4.1% | 6.9% | 5.2% | 0.052 | 1.13 / 1.70 s | 190 MB |
| onnx zipformer 2023-06-26 (LibriSpeech), fp32 | 8.2% | 13.5% | 10.6% | not run | not run | not run | 0.075 | 1.26 / 1.80 s | 264 MB |
| onnx zipformer 2023-06-26, int8 | 8.1% | 13.8% | 10.9% | 6.7% | 13.6% | 10.5% | 0.055 | 1.26 / 1.80 s | 72 MB |
| onnx Kroko 2025-08-06 | 14.6% | 15.7% | 15.0% | 3.7% | 5.7% | 4.4% | 0.025 | 1.90 / 2.80 s | 71 MB |
| onnx NeMo FastConformer 480 ms, int8 | 3.7% | 8.9% | 6.8% | 2.0% | 6.6% | 4.0% | 0.072 | 1.27 / 1.80 s | 137 MB |
| onnx NeMo FastConformer 80 ms, int8 | 3.1% | 9.4% | 6.2% | 3.1% | 9.4% | 5.9% | 0.182 | 1.21 / 1.60 s | 137 MB |
| onnx Nemotron 0.6B 160 ms, int8 | 2.1% | 3.9% | 2.8% | not run | not run | not run | 0.842 | 1.15 / 1.80 s | 662 MB |

- **Model size** is the sum of the files each engine loads: encoder, decoder, joiner and tokens. The zipformer int8 rows use int8 encoder and joiner with the fp32 decoder, which is how the upstream archives pair them; Kroko ships one set of files, which was used, and the NeMo and Nemotron archives ship int8 only.
- **Real-time factor** is processing time divided by audio time, median over 840 clips, on this desktop with 2 threads. It is not a phone figure: the shipped baseline measured 0.075 here against 0.10 on the OnePlus 13. The 0.6B model at 0.84 on a laptop-class CPU would not run in real time on a phone.
- **First words** is time from speech onset to the first non-empty partial, measured from the start of the clip's audio. It is set mostly by each model's chunk and look-ahead, and it is the same run for both tails.
- **Wall-clock per engine** (840 clips, 0.5 s tail, loading excluded): baseline 311 s; zipformer 06-21 fp32 215 s and int8 149 s; zipformer 06-26 fp32 220 s and int8 160 s; Kroko 75 s; NeMo 480 ms 214 s; NeMo 80 ms 534 s; Nemotron 0.6B 2,450 s (about 41 minutes). Peak resident memory of the Python process (`/usr/bin/time -v`): baseline not measured; Kroko 196 MB; zipformer 06-26 int8 184 MB, fp32 396 MB; zipformer 06-21 int8 293 MB, fp32 534 MB; NeMo 480 ms 275 MB, 80 ms 273 MB; Nemotron 985 MB. These are desktop process figures, not phone PSS.

### Reading the numbers

- **The shipped model's ONNX export is the same model.** Its fp32 export scores identically to the ncnn baseline. Its int8 export costs 0.3 points across the noisy conditions (5.7% against 5.4%) and shrinks the encoder from 354 MB to 188 MB, so int8 works on this model under ONNX where it failed under ncnn (#287).
- **Kroko only looks bad at 0.5 s.** It lags: its first words arrive about 0.8 s later than the others, and it drops the last words of a clip unless given a longer tail. With a 2.0 s tail it matches or beats the baseline (4.4% against 5.0% across the noisy conditions, 5.7% against 6.8% in café at 5 dB) in 71 MB. Its licence (CC-BY-SA on the community models, per Banafo) was already noted in #287 as a problem.
- **The 2023-06-26 LibriSpeech-only zipformer is about twice as error-prone as libri-giga in noise** (10.5% against 5.0%), matching the #285 finding that LibriSpeech-only training is the weak point.
- **The NeMo FastConformer exports** score well in clean audio and are about level with the baseline in noise at 480 ms (4.0% against 5.0%), but see the VCTK caution above. 80 ms is no better than 480 ms and 2.5 times slower.
- **Nemotron 0.6B** is far ahead (2.8%, and 3.9% in café at 5 dB), at 662 MB and a real-time factor of 0.84 on a laptop CPU, with the same VCTK caveat. It is not a phone candidate on size or speed.
- **First-word latency** is 1.1 to 1.3 s for everything except Kroko, as in the earlier spikes; the figure is dominated by when the model commits to a first word, not by compute.

### Failures, skips and deviations

- **Nemotron 0.6B was not re-run at 2.0 s**, and the two fp32 zipformer variants were not either (they behave like their int8 pairs).
- **`bzip2` is not installed**, so the archives were extracted with Python's `tarfile` (`filter="data"`) and then deleted.
- **Two download problems:** the first VCTK pull timed out on the network and was re-run with a retry loop added to `vctk_pull.py` (the clip selection is unaffected: the retry sits after the seeded random choices, and the rebuilt manifest equals the committed one). The first archive downloader also failed on a connection timeout and was restarted with resume.
- **Not measured on desktop:** memory as PSS, load time on a phone, and anything on a real recording. Those are for the phone stage.

### Full tables

Generated by `tools/stt-spike/analyse.py`. Rows ending `-tail2s` used 2.0 s of trailing silence. The speed table's wall-clock column is the sum of per-clip processing time; it excludes model loading and, for the ncnn baseline, the per-clip recogniser re-creation, so it is smaller than the per-engine wall-clock above.

#### Host (Linux, x86_64): word error rate by condition

| Engine | clean | pcafeter-10db | straffic-10db | pstation-10db | pcafeter-5db | straffic-5db | pstation-5db | All noisy |
|---|---|---|---|---|---|---|---|---|
| ncnn-librigiga-shipped-tail2s | 4.1% | 4.7% | 4.7% | 4.4% | 6.8% | 4.2% | 5.2% | 5.0% |
| ncnn-librigiga-shipped | 6.1% | 4.8% | 5.4% | 4.9% | 7.0% | 4.7% | 5.7% | 5.4% |
| onnx-kroko-2025-08-06-tail2s | 3.7% | 4.4% | 4.7% | 3.2% | 5.7% | 3.9% | 4.7% | 4.4% |
| onnx-kroko-2025-08-06 | 14.6% | 15.6% | 15.1% | 14.1% | 15.7% | 14.5% | 15.3% | 15.0% |
| onnx-nemo-fc-480ms-int8-tail2s | 2.0% | 4.1% | 3.2% | 2.9% | 6.6% | 3.5% | 3.5% | 4.0% |
| onnx-nemo-fc-480ms-int8 | 3.7% | 6.6% | 6.3% | 5.6% | 8.9% | 6.6% | 6.6% | 6.8% |
| onnx-nemo-fc-80ms-int8-tail2s | 3.1% | 5.2% | 4.2% | 4.2% | 9.4% | 6.2% | 6.5% | 5.9% |
| onnx-nemo-fc-80ms-int8 | 3.1% | 5.4% | 4.4% | 4.3% | 9.4% | 6.6% | 6.9% | 6.2% |
| onnx-nemotron-0.6b-160ms-int8 | 2.1% | 2.1% | 2.3% | 2.5% | 3.9% | 2.4% | 3.8% | 2.8% |
| onnx-zipformer-2023-06-21-fp32 | 6.1% | 4.7% | 5.4% | 4.9% | 7.0% | 4.7% | 5.7% | 5.4% |
| onnx-zipformer-2023-06-21-int8-tail2s | 4.1% | 5.2% | 4.7% | 4.8% | 6.9% | 4.4% | 5.3% | 5.2% |
| onnx-zipformer-2023-06-21-int8 | 6.1% | 5.4% | 5.4% | 5.3% | 7.0% | 4.9% | 5.8% | 5.7% |
| onnx-zipformer-2023-06-26-fp32 | 8.2% | 11.0% | 9.9% | 9.0% | 13.5% | 9.3% | 11.1% | 10.6% |
| onnx-zipformer-2023-06-26-int8-tail2s | 6.7% | 10.5% | 9.3% | 8.7% | 13.6% | 10.3% | 10.4% | 10.5% |
| onnx-zipformer-2023-06-26-int8 | 8.1% | 11.1% | 9.9% | 9.2% | 13.8% | 10.8% | 10.9% | 10.9% |

#### Host (Linux, x86_64): word error rate by accent (clean / all noisy)

| Engine | English | Scottish | Welsh | Irish | NorthernIrish | Indian |
|---|---|---|---|---|---|---|
| ncnn-librigiga-shipped-tail2s | 3.7% / 5.7% | 2.6% / 2.2% | 8.5% / 6.4% | 4.9% / 5.2% | 4.6% / 6.9% | 3.3% / 4.8% |
| ncnn-librigiga-shipped | 5.9% / 6.1% | 4.6% / 2.6% | 14.9% / 9.6% | 8.8% / 5.8% | 4.6% / 6.8% | 3.3% / 4.8% |
| onnx-kroko-2025-08-06-tail2s | 5.3% / 4.9% | 1.0% / 2.8% | 6.4% / 6.4% | 4.4% / 5.4% | 4.0% / 6.0% | 2.7% / 2.2% |
| onnx-kroko-2025-08-06 | 22.5% / 21.8% | 6.7% / 8.2% | 17.0% / 15.2% | 17.6% / 17.0% | 13.2% / 15.6% | 12.0% / 12.1% |
| onnx-nemo-fc-480ms-int8-tail2s | 3.2% / 4.9% | 0.0% / 1.5% | 4.3% / 6.7% | 2.4% / 6.0% | 2.3% / 3.8% | 1.3% / 2.7% |
| onnx-nemo-fc-480ms-int8 | 4.8% / 9.5% | 0.5% / 2.0% | 10.6% / 11.7% | 4.9% / 10.2% | 2.9% / 4.4% | 3.3% / 5.9% |
| onnx-nemo-fc-80ms-int8-tail2s | 4.3% / 7.7% | 2.1% / 4.4% | 6.4% / 6.4% | 2.9% / 6.5% | 2.3% / 5.7% | 3.3% / 5.1% |
| onnx-nemo-fc-80ms-int8 | 4.3% / 8.0% | 2.1% / 4.4% | 6.4% / 6.4% | 2.9% / 7.2% | 2.3% / 5.7% | 3.3% / 5.1% |
| onnx-nemotron-0.6b-160ms-int8 | 4.3% / 3.7% | 1.0% / 2.0% | 4.3% / 3.9% | 2.0% / 3.4% | 0.6% / 2.2% | 2.0% / 2.4% |
| onnx-zipformer-2023-06-21-fp32 | 5.9% / 6.1% | 4.6% / 2.6% | 14.9% / 9.2% | 8.8% / 5.8% | 4.6% / 6.8% | 3.3% / 4.8% |
| onnx-zipformer-2023-06-21-int8-tail2s | 3.7% / 6.2% | 2.6% / 2.4% | 8.5% / 6.4% | 4.9% / 5.4% | 4.6% / 7.0% | 3.3% / 5.0% |
| onnx-zipformer-2023-06-21-int8 | 5.9% / 6.7% | 4.6% / 2.8% | 14.9% / 9.9% | 8.8% / 5.9% | 4.6% / 6.9% | 3.3% / 5.0% |
| onnx-zipformer-2023-06-26-fp32 | 8.0% / 11.8% | 4.6% / 7.6% | 14.9% / 14.5% | 12.2% / 12.0% | 6.9% / 9.2% | 7.3% / 11.7% |
| onnx-zipformer-2023-06-26-int8-tail2s | 4.3% / 10.0% | 2.1% / 6.4% | 10.6% / 17.7% | 11.7% / 12.2% | 6.9% / 10.2% | 7.3% / 12.1% |
| onnx-zipformer-2023-06-26-int8 | 8.0% / 11.9% | 4.1% / 7.7% | 14.9% / 14.5% | 12.2% / 12.4% | 6.9% / 10.1% | 7.3% / 11.7% |

#### Host: speed

| Engine | Real-time factor (median) | First words shown, after speech starts (median / p95) | Wall-clock, 840 clips | Model on disk |
|---|---|---|---|---|
| ncnn-librigiga-shipped-tail2s | 0.120 | 1.13 s / 1.70 s | 6.4 min (processing only) | 141 MB |
| ncnn-librigiga-shipped | 0.075 | 1.13 s / 1.70 s | 3.8 min (processing only) | 141 MB |
| onnx-kroko-2025-08-06-tail2s | 0.035 | 1.90 s / 2.80 s | 1.7 min (processing only) | 71 MB |
| onnx-kroko-2025-08-06 | 0.025 | 1.90 s / 2.80 s | 1.2 min (processing only) | 71 MB |
| onnx-nemo-fc-480ms-int8-tail2s | 0.098 | 1.27 s / 1.80 s | 4.7 min (processing only) | 137 MB |
| onnx-nemo-fc-480ms-int8 | 0.072 | 1.27 s / 1.80 s | 3.6 min (processing only) | 137 MB |
| onnx-nemo-fc-80ms-int8-tail2s | 0.256 | 1.21 s / 1.60 s | 12.2 min (processing only) | 137 MB |
| onnx-nemo-fc-80ms-int8 | 0.182 | 1.21 s / 1.60 s | 8.9 min (processing only) | 137 MB |
| onnx-nemotron-0.6b-160ms-int8 | 0.842 | 1.15 s / 1.80 s | 40.8 min (processing only) | 662 MB |
| onnx-zipformer-2023-06-21-fp32 | 0.073 | 1.13 s / 1.70 s | 3.6 min (processing only) | 357 MB |
| onnx-zipformer-2023-06-21-int8-tail2s | 0.071 | 1.13 s / 1.70 s | 3.4 min (processing only) | 190 MB |
| onnx-zipformer-2023-06-21-int8 | 0.052 | 1.13 s / 1.70 s | 2.5 min (processing only) | 190 MB |
| onnx-zipformer-2023-06-26-fp32 | 0.075 | 1.26 s / 1.80 s | 3.7 min (processing only) | 264 MB |
| onnx-zipformer-2023-06-26-int8-tail2s | 0.076 | 1.26 s / 1.80 s | 3.7 min (processing only) | 72 MB |
| onnx-zipformer-2023-06-26-int8 | 0.055 | 1.26 s / 1.80 s | 2.7 min (processing only) | 72 MB |
