## Comparing sherpa-onnx speech models with the shipped sherpa-ncnn model: spike results

For #383. The harness is `tools/stt-spike/`, with the same clips, noise and scoring as [#285](../285-speech-to-text/results.md) and [#287](../287-speech-to-text-models/results.md). Desktop only: no model went forward to a phone test.

### Question

The #287 spike ruled out newer English streaming models because they only run on sherpa-onnx, which needs ONNX Runtime. Are any of them better enough to justify switching runtimes?

### Decision

Keep sherpa-ncnn and the libri-giga model (ADR-0013). Nothing changes in the app.

- **Changing the runtime gains nothing.** The same libri-giga model scores identically on ONNX Runtime. Its int8 version (190 MB) is no smaller than the shipped fp16 ncnn files (141 MB).
- **The only model clearly ahead is NVIDIA's**, and it is ruled out. NVIDIA isn't on either BDS list that ADR-0002 checks, but AFSC Investigate lists it as a supplier to the Israeli military. AFSC cites disclosed Israeli Ministry of Defense purchases of Jetson and DGX products, and NVIDIA's Jetson TX2 chip in Elbit's Lanius drones ([AFSC](https://investigate.afsc.org/company/nvidia), valid as of 18 March 2025). The gain doesn't justify that, and it would also need a screening exception for ONNX Runtime.
- **Kroko is ruled out** for its licence and its latency (below).

### Models tested

| Model | Trained by | Training data | Licence |
|---|---|---|---|
| Shipped: libri-giga 2023-04-04 on sherpa-ncnn | k2-fsa icefall | LibriSpeech, GigaSpeech | Apache-2.0 |
| Zipformer 2023-06-21 on sherpa-onnx (the same libri-giga model) | k2-fsa icefall | LibriSpeech, GigaSpeech | Apache-2.0 |
| Zipformer 2023-06-26 | k2-fsa icefall | LibriSpeech | Apache-2.0 |
| Kroko English 2025-08-06 | Banafo | Not stated | Unclear: the model card says the licence is "still under consideration", with free non-commercial use and paid commercial use |
| NeMo FastConformer streaming 80 ms and 480 ms | NVIDIA (`stt_en_fastconformer_hybrid_large_streaming_*`, converted to ONNX by k2-fsa's export script) | NeMo ASRSET 3.0: LibriSpeech, Fisher, Switchboard, WSJ and others | Not stated on NVIDIA's page for these models |
| Nemotron speech streaming English 0.6B | NVIDIA | About 530k hours, including VCTK | NVIDIA Open Model License |

### Results

Word error rate on the desktop. Lower is better. Each condition is 120 clips, read speech from 20 speakers with British, Irish and Indian-English accents. Café is DEMAND café noise at 5 dB. Rows use a 2.0 s silence tail, which matches the app's pause rule. At 0.5 s, the tail used in #285 and #287, sherpa-ncnn and Kroko drop the last word of some clips. See `raw/summary-desktop.md` for both.

| Model | Clean | Café 5 dB | All noisy | Model size | Real-time factor | First words, median |
|---|---|---|---|---|---|---|
| **Shipped libri-giga (ncnn)** | 4.1% | 6.8% | 5.0% | 141 MB | 0.075 | 1.13 s |
| Same model, ONNX int8 | 4.1% | 6.9% | 5.2% | 190 MB | 0.052 | 1.13 s |
| Zipformer 2023-06-26, int8 | 6.7% | 13.6% | 10.5% | 72 MB | 0.055 | 1.26 s |
| Kroko | 3.7% | 5.7% | 4.4% | 71 MB | 0.025 | 1.90 s |
| NeMo FastConformer 480 ms, int8 | 2.0% | 6.6% | 4.0% | 137 MB | 0.072 | 1.27 s |
| NeMo FastConformer 80 ms, int8 | 3.1% | 9.4% | 5.9% | 137 MB | 0.182 | 1.21 s |
| Nemotron 0.6B, int8 (0.5 s tail only) | 2.1% | 3.9% | 2.8% | 662 MB | 0.842 | 1.15 s |

Real-time factor and latency are from an i7-1185G7 laptop with 2 threads, not a phone.

- **NVIDIA's models may be flattered.** VCTK, the test audio, is in Nemotron's training data and is listed for a sibling of the FastConformer models. A fair comparison would need recordings no model has seen.
- **Kroko is accurate and small, but slow to show words.** Its first words appear about 0.8 s later than the shipped model's, which is noticeable in live typing.
- **Nemotron isn't a phone candidate** on size or speed.

### Screening (ADR-0002)

Checked on 3 December 2026 against the two BDS pages ADR-0002 names, and AFSC Investigate for NVIDIA.

| Dependency | Maintainer | On a list | Note |
|---|---|---|---|
| sherpa-onnx | k2-fsa | N | Needs ONNX Runtime at run time |
| ONNX Runtime | Microsoft | Y | BDS consumer boycott priority target. ncnn is a viable alternative, so the free-tool exception doesn't clearly apply. |
| NeMo and Nemotron models | NVIDIA | N | Not a BDS target, but listed by AFSC as a supplier to the Israeli military. Ruled out on that evidence. |
| Kroko | Banafo | N | Ruled out on licence and latency |

### Raw data

`raw/` holds every desktop transcript (`host-*.json`) and the generated summary with per-accent tables and memory figures. The summary was written before the NeMo export's source was traced. It says the source is "not stated", but k2-fsa's export script loads NVIDIA's `stt_en_fastconformer_hybrid_large_streaming_{80,480}ms` checkpoints by name.
