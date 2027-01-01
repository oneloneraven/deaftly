# Issue #715: the second article's figures on the corrected phone run, results

The figures that the article "Part II: Squiggle Whack-a-mole" (deaftly.com) relies on, measured again on spike #487's phone run, which put 0.5 s of silence before each clip. The plan is in `plan.md`; every step is in `raw/labbook.md` with its time.

The verdicts cover what was tested here: the shipped model with greedy search on the phone corpus harness, marking as the app's code does it today, and the rescoring variants and models listed below, on EdAcc's validation split and VCTK.

## Answer

- **No rescoring variant meets the decision rules, as before.** On held-out conversation the best cut everyday-word errors by 3.2% (SmolLM2-135M and its Instruct version), against the 5% required. Those two also harmed 1.3% of messages, against a limit of 0.5%.
- **The three cautious variants now stay within the harm limit on conversation**, which only one did in #450: G harmed 0.18%, K-T 0.32% and K-M 0.36%. Their gains are 0.6%, 2.1% and 2.2%.
- **On read speech (VCTK) the cautious variants pass both the gain and harm limits**, with cuts of 8.8% to 12.8%. VCTK is not the product's use, and the Instruct model's measured memory (212 MB) is still over the 200 MB limit.
- **At the default level, marking finds 27.6% of wrong words on conversation** and marks 2.0% of right words; 75.0% of marks are on an error. Where a mark covers one wrong word, the first suggestion is right 19.3% of the time and one of the three 22.1%.

## Data

- **Tuning:** the 1,000 EdAcc test-split clips #448 tuned on, from #487's run, with #448's desktop transcript of the previous segment as context.
- **Held out:** EdAcc validation, 9,786 segments from 31 conversations, and VCTK with noise, 819 clips from 20 speakers. Rescoring was scored once. The phone's own text of the previous segment is the context for EdAcc; VCTK has none.
- **Measures:** as in the plan. Everyday WER counts errors on everyday reference words, plus all insertions, over everyday reference words, with filler words left out. "Harmed" is the share of all messages that were right and became wrong, and "fixed" the reverse. Intervals are 95% cluster bootstrap intervals (10,000 resamples, seed 448).

## Marking and suggestions

The phone's text and guesses replayed through the app's current correction, filler word, capital letter and marking code (`ReplayTest.kt`).

| Set | Level | Wrong words marked | Right words marked | Marks on wrong words |
|---|---|---|---|---|
| EdAcc validation | UnknownWords | 6.5% (5.9 to 7.3) | 0.1% (0.1 to 0.2) | 89.9% (86.6 to 92.6) |
| EdAcc validation | Tight (default) | 27.6% (26.4 to 28.8) | 2.0% (1.8 to 2.2) | 75.0% (73.0 to 76.7) |
| EdAcc validation | Medium | 31.2% (29.8 to 32.6) | 2.6% (2.3 to 3.0) | 70.8% (68.9 to 72.5) |
| VCTK | UnknownWords | 7.7% (2.8 to 14.1) | 0.0% (0.0 to 0.0) | 100.0% (100.0 to 100.0) |
| VCTK | Tight (default) | 26.5% (17.2 to 37.5) | 1.9% (1.2 to 2.7) | 36.2% (22.8 to 52.9) |
| VCTK | Medium | 40.6% (30.9 to 51.2) | 3.6% (2.6 to 4.6) | 29.9% (20.2 to 41.5) |

Suggestions, for marks that cover exactly one word which is a substitution error:

| Set | Level | Marks counted | First suggestion right | Any of the three right |
|---|---|---|---|---|
| EdAcc validation | UnknownWords | 1,261 | 7.3% (5.7 to 9.0) | 9.7% (8.0 to 11.4) |
| EdAcc validation | Tight (default) | 3,044 | 19.3% (17.7 to 21.3) | 22.1% (20.3 to 24.2) |
| EdAcc validation | Medium | 3,382 | 19.7% (18.2 to 21.3) | 22.5% (20.9 to 24.3) |
| VCTK | UnknownWords | 18 | 33.3% (0.0 to 64.7) | 44.4% (9.1 to 76.9) |
| VCTK | Tight (default) | 54 | 53.7% (31.0 to 74.2) | 59.3% (38.3 to 78.4) |
| VCTK | Medium | 70 | 55.7% (36.7 to 71.9) | 61.4% (43.5 to 76.9) |

The phone run also recorded how long marking took per message, with the app build of that run, not today's code: median 2.6 ms, 95th percentile 820 ms and maximum 3.9 s on EdAcc validation; 1.1 ms, 352 ms and 0.9 s on VCTK.

## Rescoring

Each rescoring row changes the engine's own text. The correction model row is the app's correction model applied to the same text, shown beside them; it and rescoring were not combined.

### Settings, chosen on the tuning clips

The grids and selection rules are those of #448 and #450. The engine's own text has 25.31% everyday WER on the tuning clips. The settings were committed before the held-out sets were scored.

| Variant | λ | β | Margin δ | Tuning everyday WER | Tuning harm |
|---|---|---|---|---|---|
| Highest engine score | 0 | 0 |  | 25.38% | 2.4% |
| Trigram | 0.3 | 0 |  | 24.94% | 0.9% |
| SmolLM2-135M | 1 | 0 |  | 24.66% | 1.2% |
| SmolLM2-135M-Instruct | 1 | 0 |  | 24.66% | 1.0% |
| G, margin | 0.75 | 1 | 3 | 25.14% | 0.2% |
| K-T, inside Tight marks | 0.5 | 0.5 | 1 | 24.75% | 0.0% |
| K-M, inside Medium marks | 0.5 | 0.5 | 1 | 24.73% | 0.0% |

λ = 1 is the largest value in the grid, and both unrestricted models chose it. Larger values were not tried, because the plan keeps the original grids. The two models tie exactly on the tuning clips: they choose differently for 75 of the 1,000, and their error totals happen to be equal.

### EdAcc validation (conversation)

| Text | Everyday WER | Difference in points (95% interval) | Relative | Better / worse | Harmed | Fixed |
|---|---|---|---|---|---|---|
| Engine's own text | 23.03% | | | | | |
| App's correction model | 22.85% | -0.18 (-0.22 to -0.15) | -0.8% | 280 / 65 | 0.06% | 0.71% |
| Highest engine score | 23.03% | +0.01 (-0.14 to +0.15) | 0.0% | 1,322 / 1,610 | 2.54% | 1.54% |
| Trigram | 22.66% | -0.37 (-0.50 to -0.25) | -1.6% | 1,408 / 1,253 | 1.63% | 1.83% |
| SmolLM2-135M | 22.29% | -0.74 (-0.85 to -0.63) | -3.2% | 1,619 / 1,058 | 1.32% | 2.21% |
| SmolLM2-135M-Instruct | 22.29% | -0.74 (-0.86 to -0.62) | -3.2% | 1,630 / 1,058 | 1.33% | 2.24% |
| G, margin | 22.89% | -0.14 (-0.18 to -0.11) | -0.6% | 304 / 141 | 0.18% | 0.66% |
| K-T, inside Tight marks | 22.55% | -0.48 (-0.57 to -0.38) | -2.1% | 938 / 497 | 0.32% | 1.24% |
| K-M, inside Medium marks | 22.52% | -0.51 (-0.61 to -0.41) | -2.2% | 1,015 / 547 | 0.36% | 1.33% |

### VCTK (read speech)

| Text | Everyday WER | Difference in points (95% interval) | Relative | Better / worse | Harmed | Fixed |
|---|---|---|---|---|---|---|
| Engine's own text | 4.54% | | | | | |
| App's correction model | 4.51% | -0.03 (-0.10 to 0.00) | -0.7% | 1 / 0 | 0.00% | 0.12% |
| Highest engine score | 5.37% | +0.83 (+0.27 to +1.46) | +18.2% | 12 / 67 | 7.45% | 1.47% |
| Trigram | 4.77% | +0.23 (-0.11 to +0.58) | +5.1% | 19 / 34 | 3.05% | 1.95% |
| SmolLM2-135M | 3.85% | -0.69 (-1.28 to -0.15) | -15.2% | 51 / 24 | 1.10% | 5.13% |
| SmolLM2-135M-Instruct | 3.72% | -0.83 (-1.41 to -0.29) | -18.2% | 54 / 18 | 0.98% | 5.25% |
| G, margin | 4.05% | -0.49 (-0.75 to -0.26) | -10.8% | 24 / 0 | 0.00% | 1.71% |
| K-T, inside Tight marks | 4.14% | -0.40 (-0.65 to -0.17) | -8.8% | 25 / 5 | 0.12% | 2.08% |
| K-M, inside Medium marks | 3.96% | -0.58 (-1.01 to -0.20) | -12.8% | 33 / 8 | 0.49% | 2.81% |

### SmolLM2-135M-Instruct against the alternatives

Difference in everyday WER, in points; negative means the model did better.

| Compared with | EdAcc validation | VCTK |
|---|---|---|
| Highest engine score | -0.74 (-0.86 to -0.63), 1,586 better and 628 worse | -1.65 (-2.28 to -1.04), 101 better and 10 worse |
| Trigram | -0.36 (-0.45 to -0.27), 879 better and 416 worse | -1.06 (-1.55 to -0.56), 61 better and 10 worse |
| App's correction model | -0.55 (-0.68 to -0.43), 1,505 better and 1,106 worse | -0.80 (-1.37 to -0.27), 53 better and 18 worse |

On conversation the model removes more errors than the app's correction model, but measured against the engine's own text it makes far more messages worse (1,058 against 65) and harms more (1.33% against 0.06%).

### Examples, SmolLM2-135M-Instruct on EdAcc validation

Of messages with 6 to 12 reference words, 63 went from wrong to right and 36 from right to wrong. Three of each:

| | Engine's own text | After rescoring |
|---|---|---|
| Fixed | They're really big when they're dumplings actually | they're not really big when they're dumplings actually |
| Fixed | All right And would you like to go back to unkong | all right and would you like to go back to hong kong |
| Fixed | Ok um I have alread button as well but it's ok | ok um i have a record button as well but it's ok |
| Harmed | It sounds really grim I would not want to go there | it sounds really great i would not want to go there |
| Harmed | Is the city walkable or do you have to take public transport | is the city walkable or do you have to take public transportation |
| Harmed | No I think it's good to know your limits instead | no i think it's good to know your limits instead of |

The harmed examples show the model preferring a commoner phrasing over what was said. This is a reading of examples, not a measured cause.

## Decision rules

Adopt needs everyday errors down by at least 5% with the interval below zero, at most 0.5% of messages harmed, and at most 300 ms, 150 MB of file and 200 MB of memory added. As in #448 and #450, the decision rests on the conversation set.

| Variant | Conversation: gain | Conversation: harm | Read speech: gain | Read speech: harm | Cost (#448) | Adopt |
|---|---|---|---|---|---|---|
| Highest engine score | Fail (0.0%) | Fail (2.54%) | Fail (+18.2%) | Fail (7.45%) | Adds no model | No |
| Trigram | Fail (-1.6%) | Fail (1.63%) | Fail (+5.1%) | Fail (3.05%) | Not measured | No |
| SmolLM2-135M | Fail (-3.2%) | Fail (1.32%) | Pass (-15.2%) | Fail (1.10%) | Memory not measured | No |
| SmolLM2-135M-Instruct | Fail (-3.2%) | Fail (1.33%) | Pass (-18.2%) | Fail (0.98%) | Fail: memory | No |
| G, margin | Fail (-0.6%) | Pass (0.18%) | Pass (-10.8%) | Pass (0.00%) | Fail: memory | No |
| K-T, inside Tight marks | Fail (-2.1%) | Pass (0.32%) | Pass (-8.8%) | Pass (0.12%) | Fail: memory | No |
| K-M, inside Medium marks | Fail (-2.2%) | Pass (0.36%) | Pass (-12.8%) | Pass (0.49%) | Fail: memory | No |

Cost was not measured again. #448 reported about 0.18 s per message at the 95th percentile and 145 MB of file for the Instruct model, both within the limits, and 212 MB of memory, over the limit. The base model's memory was not measured separately.

## Compared with #448 and #450

The earlier figures are from a different held-out set (half of EdAcc's test split, 4,508 segments) and from the run without silence first, so differences in size cannot be put down to either change alone.

| Variant | Conversation, then | now | Harm then | now | VCTK, then | now |
|---|---|---|---|---|---|---|
| Highest engine score | -0.2% | 0.0% | 2.28% | 2.54% | +12.1% | +18.2% |
| Trigram | -1.7% | -1.6% | 1.02% | 1.63% | -1.0% | +5.1% |
| SmolLM2-135M | -2.3% | -3.2% | 1.06% | 1.32% | -14.8% | -15.2% |
| SmolLM2-135M-Instruct | -2.5% | -3.2% | 1.13% | 1.33% | -17.6% | -18.2% |
| G | -0.1% | -0.6% | 0.58% | 0.18% | -16.6% | -10.8% |
| K-T | -1.3% | -2.1% | 0.38% | 0.32% | -6.9% | -8.8% |
| K-M | -1.4% | -2.2% | 0.51% | 0.36% | -11.7% | -12.8% |

Relative changes in everyday WER. What reads differently:

- **Harm of the cautious variants.** G and K-M are now within the 0.5% limit on conversation, where they were over it. The settings were chosen again, with larger margins than in #450 (δ 3, 1 and 1 for G, K-T and K-M, against 1, 0.5 and 0.5), and the held-out set changed.
- **G on conversation.** Its interval crossed zero in #450; it now lies wholly below zero. The gain is still far under 5%.
- **Trigram on VCTK.** The point estimate changed from a small gain to a small loss. Both intervals include zero.
- **The verdict does not change.** No variant is adopted.

Marking figures differ from #448's for a further reason: the app's marking and text steps have changed since, including the correction model and the words it no longer marks (#714).

## Scoring checks

- The engine's text and the correction model's score exactly as Part I's published figures (`../487-edge-words/raw/article-part1.json`): 23.03% and 22.85% everyday WER on EdAcc validation, 4.54% and 4.51% on VCTK, 280 messages better and 65 worse.
- The marking count in `article_part2.py`, run on the marks the phone recorded, gives 28.4% of wrong words marked, 2.05% of right words marked and 74.1% of marks on errors (EdAcc validation, default level), the same as #448's scorer gives for them. The replay through today's code gives 27.6%, 2.0% and 75.0%.
- The faster model scoring, which reads each message's context once, gave the same 260 scores as #448's (largest difference 0.00000).
- The score caches cover all 41,670 texts needed by all three scorers.

## Limits

- Not re-scored: choosing, rewriting, surprise and reordering approaches, the other models, the 4-bit model and the sentence context experiments (#453, #455). Their published results are from the first run.
- K-T and K-M restrict changes to the marks recorded on the phone during the run, from the app before #714, not to the replayed marks in the tables above.
- Rescoring was applied to the engine's own text. Rescoring on top of the correction model was not tested.
- Speed, memory and file size come from #448. No ceiling (the best of the engine's own guesses) was measured here, and the cause of the shortfall was not investigated.
- The corpora were played to the recogniser from files, one fresh recogniser per clip; live use was not measured.
- EdAcc validation has now been scored for rescoring, so any further tuning needs a new held-out set.

## Next avenue

If rescoring is taken up again, the untested cases are λ above 1 and rescoring combined with the correction model. Both can reuse the cached scores on the tuning clips at little cost, but need a fresh held-out set, and the memory limit would still apply.

## Recompute

The runs, references, data split and correction model changes are the published files of #448 and #487. The tuning clips' context is `raw/tuning-context.json`. Also needed are jiwer, numpy, SCOWL, the app's built word lists, llama.cpp for the two models (see `fastlm.py`), the models listed in #448 in `work/models`, and the LibriSpeech trigram. From `tools/research-448`:

```
article_part2.py export val val.tsv          # and vctk
# copy ReplayTest.kt into core's tests and run it (see its header), then gzip its output to raw/replay-val.tsv.gz
article_part2.py marking
article_part2.py lm trigram                  # and base, instruct; about 1 h 47 min each for the two models
article_part2.py tune engine                 # and trigram, base, instruct, G, K-T, K-M
article_part2.py final
```

The score caches (`work/715/`) are not tracked. `raw/` holds the lab book, the replays, the tuning clips' context, the tuning grids, `marking.json`, `rescoring.json` and checksums. Nothing was downloaded.
