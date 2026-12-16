# Spike #448: voice typing evidence and small language models

Re-measures the shipped voice typing on a phone, and tests whether a language model of 150 MB or less can correct it. Every figure here comes from a file in `raw/`; `evidence.md` maps each one to its file and the command that produced it.

**Note, 2026-12-16.** Spike #487 found that the phone corpus harness fed each clip from its first sample with no silence before it, so speech that starts at once lost its opening words. The absolute error rates here were measured that way and are higher than with silence first (EdAcc validation 26.36% against 25.66%; EdAcc test development part 29.37% against 28.43%). Comparisons within this spike used the same runs throughout. See `../487-edge-words/results.md`.

## Set-up

- **Device:** OnePlus 13, charging, screen on. The app's own pipeline (recogniser, British spelling, marking at each level) runs in `SpeechCorpusTest`, one fresh recogniser per clip, 100 ms chunks plus 3 s of silence.
- **Harness:** `SpeechCorpusTest` (app instrumented test) and `SuggestionPoolProbe` (core test) are kept on branch `spike/448-voice-typing-evidence` and not merged.
- **Corpora:**
  - VCTK with DEMAND noise: 819 distinct clips (117 recordings × clean and 6 noisy conditions), 20 speakers.
  - EdAcc test split: 9,228 segments, 30 conversations, split by conversation and accent family with seed 448 into dev (15 conversations, 4,720 segments) and test (15, 4,508).
  - Phone results cover all of VCTK, all of EdAcc test, and 1,523 dev segments at the time of writing. The dev run continues; nothing here depends on the rest of dev.
- **Metric:** everyday WER. Errors on reference words at SCOWL level 50 or below, plus all insertions, over everyday reference words. Normalisation is in `tools/research-448/common.py`.
- **Memory:** MB means 10⁶ bytes, converted from the kibibytes Android reports. An earlier version of this page divided by 1,024 and so gave mebibytes labelled MB (345 and 403 for PSS), and gave 207 MB for the language model's 206,672 KiB.
- **Statistics:** 95% cluster bootstrap (10,000 resamples, seed 448; clusters are speakers for VCTK, conversations for EdAcc), exact sign test, Holm correction on the test set.
- **Decision rules, fixed before any language model experiment:** at least 5% relative everyday-WER reduction with the interval below 0; harm at most 0.5% of messages; phone p95 at most 300 ms per message; file at most 150 MB; at most 200 MB extra memory.

## The shipped system

| | VCTK, 819 clips | EdAcc test, 4,508 segments |
|---|---|---|
| WER | 4.4% (3.4% to 5.5%) | 25.1% (19.9% to 30.1%) |
| Everyday WER | 4.4% (all words everyday) | 24.7% (19.4% to 29.7%) |
| Rare / unlisted reference words | 0 / 0 | 426 (0.5%) / 294 (0.4%) |
| Beam search's first choice instead of greedy | 5.3%; 71 clips worse, 13 better, p = 7.9×10⁻¹¹ | 25.0%; CI of difference −0.0 to +0.8 points |
| Segments with no message | 1 | 952 (median 0.28 s long; 2.9% of reference words) |
| Real-time factor, mean / p95 | 0.116 / 0.132 | 0.149 / 0.184 |
| Slowest chunk, p95 / max | 52 / 57 ms | 66 / 90 ms |
| PSS max | 362 MB | 422 MB |
| Model load, median | 781 ms | 1,512 ms |

Under the #448 normaliser, the #382 phone transcripts (fp16, before British spelling) score 4.45% and this run's score 4.44%; 798 of 819 are identical (`raw/reconcile.txt`). The 4.9% and 5.4% in earlier docs were a scoring difference.

### Marking

| Level | VCTK: errors marked | VCTK: correct marked | VCTK: marks on errors | EdAcc test: errors marked | EdAcc test: correct marked | EdAcc test: marks on errors |
|---|---|---|---|---|---|---|
| UnknownWords | 8.2% | 0.0% | 100% | 7.8% | 0.2% | 85.3% |
| Tight (default) | 26.7% | 1.7% | 37.3% | 28.5% | 2.2% | 72.1% |
| Medium | 39.5% | 3.4% | 31.0% | 31.4% | 2.7% | 69.2% |

Suggestion 1 right for marked single-word substitutions: VCTK 27 of 50 (top 3 the same); EdAcc test 13.7% (top 3 15.7%).

Marking time per message on EdAcc test: median 3.6 ms, p95 1.18 s, max 3.9 s.

## Small language models

Nine GGUF models from 61 to 145 MB (`raw/downloads.tsv`), plus the LibriSpeech pruned trigram as a non-neural reference. Scoring reproduces each model's free distribution to within 2×10⁻⁵ per token (`raw/lm-selfcheck.txt`).

### Development data (EdAcc dev; 1,000 segments for A, B and E, 400 of them for C and D)

- **C, choose an option (grammar-constrained):** 4 instruct models × c0, c3, c0-ctx, c3-ctx. Nothing improved. SmolLM-135M and Minueza-32M-Chat nearly always chose option 1, the shown text. SmolLM2-135M-Instruct raised everyday WER by 3.3% to 7.2% relative, with harm 3.0% to 6.5%.
- **D, rewrite:** 4 models × d0, d3, d8 with and without context, raw, cleaned, and guards of 1 to 3 words. Unguarded, everyday WER rose by 87% to 262% (SmolLM2) and 322% to 538% (SmolLM, Minueza). Guarded, no variant had a CI below 0.
- **E, surprisal marking:** dominated at every threshold by the shipped Medium level (precision 69.1%, recall 32.2%, 2.8% of correct words marked).
- **B, suggestion reranking:** the app's 20-deep pool holds the right word for 18.1% of marked substitutions, against 15.9% in the shipped top 3. No model's order beat the shipped order.
- **A, n-best rescoring** (`am + λ·lm + β·words`; context is the previous segment's last 60 words): all models improve. Best was SmolLM2-135M base with context, at λ 0.5, β 0: 26.23% to 25.06%. Beam scores alone (λ 0) give 25.69%. A confidence gate cuts the gain to under 1%, because the shown text is a hypothesis for only 594 of 969 messages.

### Held-out final pass (approach A only)

| vs shipped | EdAcc test everyday WER | Rel. change (95% CI) | Better / worse | Harm | VCTK WER | Rel. change (95% CI) | Harm |
|---|---|---|---|---|---|---|---|
| Highest engine score, λ 0 | 24.62% | −0.2% (−1.3% to +1.3%) | 720 / 814 | 2.28% | 4.97% | +12.1% (+0.7% to +24.8%) | 5.98% |
| Trigram, λ 0.3 | 24.25% | −1.7% (−2.5% to −0.9%) | 744 / 589 | 1.02% | 4.39% | −1.0% (−11% to +9%) | 2.20% |
| SmolLM2-135M, λ 0.5 | 24.10% | −2.3% (−3.1% to −1.4%) | 784 / 564 | 1.06% | 3.78% | −14.8% (−26% to −5%) | 1.10% |
| SmolLM2-135M-Instruct, λ 0.5 | 24.07% | −2.5% (−3.2% to −1.5%) | 790 / 548 | 1.13% | 3.66% | −17.6% (−29% to −7%) | 0.85% |

Holm-adjusted sign tests on test: both SmolLM2 models p < 10⁻⁷; trigram p = 9.7×10⁻⁵; λ 0 p = 0.035, with more segments worse than better. Both SmolLM2 models beat the trigram on both sets, with CIs excluding 0 (`raw/final-controls.txt`).

### Phone speed and memory (llama.cpp b12969, 2 threads, `raw/phone-lm-bench.txt`)

| SmolLM2-135M-Instruct | pp64 | pp256 | Peak RSS |
|---|---|---|---|
| Q8_0 | about 2,100 t/s | about 1,420 t/s (0.18 s) | 212 MB (`-lm none`), 324 MB (mmap) |
| Q4_K_M | about 340 t/s | about 330 t/s | not measured reliably |

Rescoring reads a median of 57 tokens per message (p95 219, max 337; `raw/dev-checks.txt`).

## Decision

No approach meets the decision rules. Rescoring with SmolLM2-135M(-Instruct) is the only one that helps: −2.5% relative on held-out conversation, against a 5% threshold. Harm is 1.1%, against a 0.5% limit, and memory is 212 MB, against a 200 MB limit. Speed (0.18 s at p95) and file size (145 MB) pass. C and D make transcripts worse in every configuration.

## Findings to raise, not fixed here

- The shipped word list omits SCOWL abbreviations, so "TV", "UK", "maths" and "covid" are marked as unknown.
- Proper nouns are shown in lower case ("london").
- Contraction variants ("I had" against "I'd") count as disagreement.
- Marking can take over a second on long messages (p95 1.18 s, max 3.9 s on EdAcc test).
- 952 of 4,508 EdAcc test segments gave no message. Most are very short, and a fresh recogniser per clip probably overstates this.

## Changes during the work

See `raw/labbook.md`. In short:

- C/D rewrites were rerun after a 48-token cap was found to truncate 30 of 397 long messages.
- Context is taken from the desktop transcript of the previous segment, capped at 60 words; approach A was re-tuned on dev with the cap before the test pass.
- `rescore.final()` was corrected to read the screening tuning.
- Contended timings and one void memory reading were discarded.
