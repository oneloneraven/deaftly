# Audit of earlier voice typing claims

Every numeric or factual claim in the voice typing article and in spikes #285, #287, #382, #383 and #398 was checked against the raw files in the repository: 179 claims in all. The check was done by a subagent and then spot-checked by hand (marked "re-verified" below). The full claim list is kept outside the repository because it quotes the owner's own test recordings.

| Status | Claims |
|---|---|
| Confirmed by recomputation | 100 |
| Consistent with the raw data, not recomputed | 24 |
| Contradicted by the raw data | 14 |
| Unsupported (no record kept) | 29 |
| Two documents disagree | 12 |

## What was confirmed

- Every WER table cell in #285, #287 and #383, and their speed and memory tables.
- The 117-recording and per-accent counts.
- The #382 disagreement, beam and language model tables.
- The #398 grid and speed figures.
- The figures quoted from PRs #387, #405 and #409.

## Contradicted or overstated, and how the article now reads

| Claim | Finding | Re-verified |
|---|---|---|
| "138,728 words" in the EdAcc test split (#398, article) | `phrase_eval.py` counts the engine's output words. Reference words after normalisation: 149,882. | Yes: `words_total += len(hyp)` at `tools/stt-spike/phrase_eval.py:72` |
| "88 minutes of speech" in the long-stream test (article) | 819 clips are 47.5 minutes of audio. With 3 s of silence after each clip, the stream is 88 minutes. PR #409 said "of audio". | Yes: 48.6 min for the 840-clip file, 47.5 min for the 819 distinct clips |
| libri-giga "ahead of or level with Google for every accent except English in noise" (#287) | Worse in four cells: clean Scottish 2.6 against 1.5, clean Indian 3.3 against 1.3, café Indian 8.0 against 5.3, café English 9.6 against 9.1. | Yes |
| "NVIDIA's models were the most accurate" (article, #383) | Nemotron was. NeMo 80 ms is worse than the shipped model in noise, and Kroko beats the shipped model in every column. | Yes, from the #383 table |
| "30% fewer errors than Google in café noise" (article) | 28%, one condition, 117 clips. Speaker-clustered 95% interval of the difference −5.2 to −0.1 points; sign test p = 0.07. | Recomputed: `raw/history-287.txt` |
| Pixel 6a "up to one and a half times as long" (article) | PR #405: 1.5 to 1.8 times. The flagship "0.12 to 0.17" has no source. | From PR #405 |
| Suggestion rankings for bouque, gimmo, cott, petul (article, #382) | Not reproduced by the current `spell.py`. | Removed from the article |
| Welsh speaker "the hardest for every engine" (#285) | True for clean speech only. | Not re-verified; not in the article |
| Google "roughly half the errors" of the best open engine (#285) | Only true comparing emulator results with the buggy desktop harness. Like for like in café 5 dB, 9.3% against 11.9% (22% fewer). | From the #285 table |
| First-round models "around 45 MB and 150 MB" (article) | The full model's files are 141 MB; the 20M model's archive is 38.8 MB. | Yes: model hub file listing and release asset size |

## Unsupported, now removed or qualified

- Own-speech results ("7 of the 8 errors"): the recordings give 11 error spans, of which the default level marks 6. The sample is too small to report.
- int8 conversion results and the "about 84 MB" estimate: no logs.
- App size before transcription: 15 MB in #285 and #287 against 17 MB in PR #299. The article now says "under 20 MB".
- Data sizes for the phrase idea (6 to 11 MB): no log; removed.
- Device and host specifications not recorded in the raw files: kept only where a PR states them.

## Documents that disagree

- **Cause of the #285 desktop gap:** #285 blames dropped frames, #287 a buffer leak, #383 the 0.5 s tail. The article no longer relies on the #285 desktop figures.
- **#382 still blames beam search for the "dededede" runaway.** PR #409 shows an fp16 overflow under greedy search. The article follows PR #409.
- **#383 speed columns:** the table rows say a 2.0 s tail, but the speed and first-words columns are from the 0.5 s runs. The article quotes only first-word latency from #383.
