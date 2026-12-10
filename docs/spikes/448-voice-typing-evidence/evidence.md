# Evidence index

Where each figure in `results.md` and in the website article "Developing Deaftly: the research and development behind Transcribe" comes from. Commands run from `tools/research-448/` with `../stt-spike/.venv/bin/python`. They read their inputs from `tools/research-448/work/`, which is git-ignored; the copies in `raw/` are the same files (the large ones gzipped).

## Inputs

| What | File | Made by |
|---|---|---|
| Clip metadata: clip, set, condition, speaker, accent, reference | `raw/meta.jsonl.gz` | `prepare_corpus.py` |
| EdAcc dev/test split by conversation | `raw/split.json` | `split.py` |
| Phone transcripts, hypotheses, marks, timings: VCTK | `raw/vctk-results.jsonl.gz` | `SpeechCorpusTest` via `run_phone.sh` |
| The same for EdAcc (all test, part of dev) | `raw/edacc-results.jsonl.gz` | as above |
| Downloads, with sizes and SHA-256 | `raw/downloads.tsv` | by hand, at download time |
| Everything that changed during the work | `raw/labbook.md` | by hand, at the time |

## Article and results figures

| Claim | Evidence | Command |
|---|---|---|
| VCTK WER 4.4% overall and by condition; beam first choice 5.3%, 71 worse and 13 better | `raw/baseline-vctk.md` | `baseline.py vctk` |
| EdAcc test WER 25.1%, everyday 24.7%, rare 0.5%, 952 segments with no message, speed, memory, accent families | `raw/baseline-edacc.md` | `baseline.py edacc` |
| Marking: errors marked, correct words marked, marks on errors, suggestion hits | `raw/baseline-vctk.md`, `raw/baseline-edacc.md` | as above |
| #382 and #448 transcripts score 4.45% and 4.44%; 798 of 819 identical | `raw/reconcile.txt` | `reconcile.py` |
| Round two: 38 against 36 errors clean, 64 against 89 in café; intervals; sign test p = 0.07 | `raw/history-287.txt` | `history.py` |
| Round one, two and three tables (WER, latency, sizes) | `docs/spikes/285-speech-to-text`, `287-speech-to-text-models`, `383-sherpa-onnx-models` raw files; recomputed in the audit | `audit.md` |
| Model file sizes: 141,314,929 bytes shipped; round one full model the same, 20M archive 38.8 MB | `SherpaSpeechRecogniser.kt` constants; model hub file listing and release asset size | `gh api repos/k2-fsa/sherpa-ncnn/releases/tags/models` |
| Long-stream failure at 991 s, 667 clips; fix costs (126 against 83 s; 55 against 51 s) | PR #409 description | |
| Pixel 6a 0.178 / 0.185 against OnePlus 13 0.100 / 0.121 | PR #405 and PR #387 descriptions | |
| Phrase idea: 1,931 rare-word errors, 49 phrase cases, 20 to 23 after contractions, 17 right phrases against 2,146 correct words marked | `raw/phrase-eval-edacc.txt`; audit | `tools/stt-spike/phrase_eval.py` |
| Marking latency median 3.6 ms, p95 1.18 s, max 3.9 s; no-message segments | `raw/dev-checks.txt` | `dev_checks.py` |
| Scorer matches each model's distribution within 2×10⁻⁵ | `raw/lm-selfcheck.txt`; batched scorer against server: `raw/fastlm-check.txt` | `lm.py`, `fastlm.py` |
| C and D: every variant, guard and cleaning, on 400 dev clips | `raw/tune-log.jsonl` (entries from 01:37Z), outputs in `raw/correct-outputs.tar.gz` | `grid_cd.sh` (`correct.py run` / `score`) |
| E: surprisal precision and recall by threshold | `raw/surprisal-screen.log` | `surprisal.py score` / `eval` |
| B: pool ceiling 18.1%, shipped top 3 15.9%, model orders | `raw/suggest-screen.jsonl` | `suggest.py run` (pool from `SuggestionPoolProbe`) |
| A: tuning grids per model, with and without context | `raw/rescore-screen-*.json`, `raw/screen-a-cap60.log` | `screen_a.sh` |
| A: held-out results, λ 0 control, trigram comparison, Holm | `raw/final-log.jsonl`, `raw/final-controls.txt`, `raw/final-controls.json` | `rescore.py final`, `final_controls.py` |
| Confidence gate result (under 1%); shown text among hypotheses for 594 of 969 | `raw/dev-checks.txt` | `dev_checks.py` |
| Tokens per message for rescoring: median 57, p95 219 | `raw/dev-checks.txt` | `dev_checks.py` |
| Phone speed and memory of SmolLM2-135M-Instruct | `raw/phone-lm-bench.txt` | `llama-bench` built from llama.cpp b12969 source with NDK r30 |

## Not evidenced, so not claimed

- **int8 conversion:** the encoder failure and any size it would have reached. No logs were kept. The article reports the failure as an observation only.
- **Owner's own recordings:** too small to report (15 messages), and not published.
- **Third-party facts** (training hours of the speech model, AFSC listing): given in the article as the source's own claim.
