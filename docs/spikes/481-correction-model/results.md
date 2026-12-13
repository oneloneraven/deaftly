# Spike #481: a correction model trained on the speech engine's real mistakes, results

Can a small correction model of our own, trained on the engine's output next to what was actually said, reduce errors in the final transcript without making messages worse, at a size and speed the phone can carry? The plan is in `plan.md`; every step, change and reason is in `raw/labbook.md` with its time.

The verdicts cover this model, these candidates and these features, as tested.

## Answer

- **Adopt, under the plan's decision rules.** On held-out EdAcc validation (9,786 segments) the model cut errors from 26.356% to 26.130%: 348 fewer errors net (95% interval 268 to 435 fewer), 308 segments better, 48 worse (0.49% of segments). It changed nothing on VCTK's clean read speech. It adds about 1.1 MB and runs its trees in 12.5 microseconds per candidate on the phone.
- **The gain is small.** It is 0.23 points, under 1% of errors, and about half of it is "yeah", "well" and repeated words that the verbatim references count. It is not the significant accuracy gain the research directive asks for.
- **Most of the gain restores short words the shown text dropped at the start or end of a message.** 80% of applied edits are such insertions, taken from the engine's own alternative guesses. The likely cause is that the app shows the greedy decode, which drops edge words that the separate beam search keeps (see "Cause"). Fixing that at the source is the next avenue and may do more than this model.
- **A trigram language model carries the gain beyond the guesses.** Grammar-rule candidates and grammar features from #466 added nothing measurable.

## Data

- **Training:** EdAcc test, training part of the #448 split by conversation (4,508 segments), plus AMI headset audio (12,917 segments, 9.8 h, 19 meetings, CC BY 4.0). The AMI audio was run through the app's own speech pipeline on the phone overnight; every segment completed.
- **Development:** EdAcc test, development part (1,523 segments). Used for every feature, model, training-set and threshold choice.
- **Held out, scored once:** EdAcc validation (9,786 segments), unscripted conversation in a wide range of English accents. VCTK (819 read clips) as a check that clean speech is not made worse.
- **Leakage guard:** the AMI trigram used for features was rebuilt without the 19 training meetings.

## Changes to the plan

All were made on development data before held-out scoring, and none changed a decision rule. Each is in the lab book.

1. **Filler-only edits removed.** 33 of the first 127 applied edits only inserted or removed "um" and similar, which verbatim references reward and a reader does not. Candidates made only of fillers are no longer generated.
2. **Threshold chosen honestly.** The plan said "tuned on development data". Tuning it on development itself gave -87, which was optimistic. The threshold is instead chosen by 5-fold cross-validation by conversation on the training data, under the harm limits, then applied unchanged.
3. **Threshold from EdAcc folds only.** With AMI in training, a threshold chosen over mixed AMI and EdAcc folds broke the 1% harm limit on development (1.77% worse), because AMI's balance of help and harm differs. The model trains on both; the threshold comes from the EdAcc folds only.
4. **Lean features.** Ablation showed the part-of-speech tags, sound distance and grammar-rule features added nothing over a trigram language model. The LibriSpeech trigram (34 MB) is over the size limit, so the shipped configuration uses the AMI trigram pruned to trigrams seen more than once (0.98 MB).
5. **Synthetic grammar errors** made development results worse (-56 against -87) and were not used, as the plan allowed.

## Result

| Held-out set | Error rate before | After | Net errors (95% interval) | Better | Worse | Edits applied |
|---|---|---|---|---|---|---|
| EdAcc validation | 26.356% | 26.130% | -348 (-435 to -268) | 308 | 48 (0.49%) | 445 |
| VCTK | 4.436% | 4.436% | 0 (0 to 0) | 0 | 0 | 1 |

Against the decision rules:

| Rule | Limit | Result | Pass |
|---|---|---|---|
| Net change interval | wholly below zero | -435 to -268 | Yes |
| Segments made worse | at most 1% | 0.49% | Yes |
| Worse against better | at most half | 48 against 308 | Yes |
| VCTK interval | not wholly above zero | 0 to 0 | Yes |
| Added size | under 5 MB | about 1.1 MB | Yes |
| Phone time per message | under 20 ms | trees 0.04 ms typical, 0.5 ms worst (phone); features 1.4 ms worst (laptop) | Yes, partly measured on the laptop |

For comparison on the same data and measure, LanguageTool added 1,098 errors with its grammar rules alone (#466), and #466's hand-written rules left errors unchanged or raised them.

### Ceiling

An oracle that applied every candidate that helps and none that hurts would take EdAcc validation from 26.36% to 23.61%. The engine's own guesses supply almost all of that; grammar candidates add 0.01 points. The model takes 0.23 of the 2.75 points available.

### Trade-off between gain and harm

Reported after held-out scoring, for the owner's decision; the threshold was not changed.

| Threshold | Net errors | Better | Worse | Worse share |
|---|---|---|---|---|
| 0.80 | -28 | 18 | 2 | 0.02% |
| 0.75 | -141 | 109 | 17 | 0.17% |
| **0.675 (frozen)** | **-348** | **308** | **48** | **0.49%** |
| 0.60 | -571 | 529 | 96 | 0.98% |
| 0.55 | -731 | 694 | 155 | 1.58% |
| 0.50 | -900 | 868 | 228 | 2.33% |
| 0.45 | -1,143 | 1,081 | 323 | 3.30% |

Accepting more harm buys more gain; at 0.45 about one segment in 30 is made worse.

## Examples

From held-out EdAcc validation. References are verbatim and lowercased.

Made better:

- Shown "going to say name", reference "not going to say names of course": the model inserts "not".
- Shown "making the other stuff as well so it'll take time", reference "yeah but you are going to be making the other stuff as well...": inserts "going to be".
- Shown "i do not actually", reference "well i do not like": inserts "well".
- Shown "i do not think", reference "i i do not think": inserts the repeated "i".

Made worse:

- Shown "like this", reference "coming like this": inserts "um and".
- Shown "i know that i know that accident yeah", reference "i know that i know that actually": inserts "yeah".
- Long segments whose shown text differs from the reference in many places, where an inserted word lands in the wrong span.

## Cause

- **Where the gain comes from.** Applied edits by kind (helpful / harmful / neutral): insertion at a message edge 258 / 40 / 58; insertion inside 35 / 6 / 7; substitution at edge 13 / 0 / 4; deletion at edge 5 / 4 / 11; substitution inside 2 / 0 / 2. The most common insertions are "yeah" (77), "i" (46), "it is" (20), "but", "so" and "it" (13 each).
- **Why edge words.** The app shows the greedy decode, while the four alternative guesses come from a separate beam search (`speech_jni.cpp`). On the EdAcc training part the shown text differs from the top guess in 3,614 of 5,748 messages. Where greedy drops a short word at a message edge and beam search keeps it, the model learns to restore it. Showing the top guess outright is not the fix: it would help 1,047 segments and hurt 1,006, and #285 and #382 found beam search often fails to end an utterance.
- **Why so little of the ceiling.** Inside a message, a guess that differs from the shown text is wrong about as often as it is right (out of fold: 200 helpful against 111 harmful substitutions at probability 0.45 or above), and the features cannot tell them apart well enough to pass the harm limit. Cross-validation reached -568 at threshold 0.35 on the training part, but with 6.4% of segments worse. The harm limit, not the model's reach, sets the gain.
- **Verbatim scoring.** Scored with discourse words ("yeah", "well", "so", "and", "but", "like", "oh") removed and repeats collapsed, the held-out gain is -176 (171 better, 41 worse), about half. The verbatim references reward restoring words a reader may not need.

## Used as intended

- The model was trained and scored on features from the same pipeline, built from the engine's real output on the phone.
- The trigram language model was applied to lowercase, unpunctuated words, the form it was built from.
- The phone evaluator matches the Python model to 1.1e-15 on all 27,577 held-out candidates.
- Not done: feature extraction (candidate generation and trigram lookups) was not ported to Kotlin, so it was timed on the laptop only. The model's own memory on the phone was not separated from the benchmark's test data (PSS rose 31 MB, most of it the parsed feature file).

## Test data and assertions

- EdAcc validation matches the product's use: unscripted conversation in many English accents. It was also #455's and #466's held-out set, but nothing here was tuned on it.
- The references are verbatim, so restoring "yeah" or a repeated "i" counts as a gain. The clean-scoring figure above bounds this.
- AMI is meeting speech with a 46.9% engine error rate, harder than EdAcc. It helped as training data only alongside EdAcc and with the threshold set on EdAcc.
- Each message's candidates are scored within its segment, so an edit that duplicates a word already in the next message counts as an error.

## Scoring checked

- The scoring is #466's (`grammar_apply.py` conventions), and its examples were read against the references.
- Bug found and fixed: the first phone benchmark failed because the feature export wrote numpy's text form of numbers. The fix changed the file format only; the trees were unchanged.
- Earlier development figures from a threshold tuned on development itself were optimistic (-87 against -27 honest) and were replaced before any decision.

## Cost

| Item | Size |
|---|---|
| Trees, 200 trees, 5,800 nodes (gzipped JSON) | 85 KB |
| Pruned AMI trigram (gzipped ARPA, 3,268 words, 84,824 trigrams) | 0.98 MB |

- **Phone:** 12.5 microseconds per candidate, about 3 candidates per message, 99 ms to load the model once.
- **Laptop (Python, i7-1185G7):** candidate generation and trigram lookups take a median of 0.17 ms per message, 1.4 ms at most.

## Next avenues

1. **Stop greedy dropping edge words at the source.** Most of this model's gain is restoring them. Comparing the greedy and beam outputs at message edges in the decoder, or decoding the last frames with the beam, would target the cause directly and may gain more than the model with no added size. Cost: a spike on the engine's decoding, reusing #382's phone harness and these AMI and EdAcc runs.
2. **Product decision: verbatim or clean transcript.** Whether "yeah", fillers and repeats should count changes what any correction is worth: this model's gain halves under clean scoring. It is the owner's decision.
3. **Product decision: harm against gain.** At threshold 0.6 the held-out gain is -571 with 0.98% of segments worse. The threshold is the owner's decision; the frozen 0.675 stays the tested result.
4. **If adopted as is:** port feature extraction to Kotlin, then time and measure memory on the phone before it ships.

## Evidence

`raw/` holds:

- the lab book;
- the frozen settings (`frozen.json`), committed before held-out scoring;
- the held-out results (`final.json`, `final.log`);
- the post-scoring analyses (`post-scoring.json`, `curve.log`, `clean.log`);
- the training-set comparison (`trainsets.log`) and feature ablation (`ablate-edacc_train.json`);
- the phone benchmark (`bench-result.txt`) and laptop timing (`time.log`);
- the audit: every edit applied on held-out data and every segment's errors before and after, re-scored independently (`audit/`);
- the downloads list with SHA-256 (`downloads.tsv`);
- checksums (`checksums.txt`).

The code is in `tools/research-448/`: `corr.py`, `ablate.py`, `corr_trainsets.py`, `corr_curve.py`, `corr_clean.py`, `corr_time.py`, `audit_481.py`, `prepare_ami.py` and `run_phone_ami.sh`. The phone benchmark is `TreeModelBenchmarkTest` on the spike branch.
