# Spike #487: keep the words the decoder drops at the start and end of messages, results

Does the shown text lose words at the start and end of messages that the engine heard, and can the decoder keep them without making messages worse? The plan is in `plan.md`; every step, change and reason is in `raw/labbook.md` with its time.

The verdicts cover what was tested here: the phone corpus harness, the shipped model with greedy search, and insertion candidates from the engine's beam guesses.

## Answer

- **Lost first words came from the test harness, not the decoder.** The corpus harness (`SpeechCorpusTest`) fed each clip from its first sample, with no silence before it. Speech that starts at the first sample loses its opening words. With 0.5 s of silence before each clip, the engine keeps them.
- **The earlier error rates were measured under that condition.** With silence first, errors fell on every set: EdAcc development 29.37% to 28.43%, EdAcc validation 26.36% to 25.66%, AMI 46.94% to 31.56%. VCTK's clean read speech rose slightly, 4.44% to 4.54%.
- **#481's correction model still passes Adopt, but its gain now comes from elsewhere.** Re-measured with its frozen settings, it cut held-out errors by 284 net (95% interval 218 to 356), with 0.60% of segments worse. Insertions at the start of a message no longer carry the gain; insertions inside the segment do.
- **Words the beam adds at the end of a message are almost always wrong.** On the EdAcc training part, 131 helpful against 4,583 harmful; on AMI, 193 against 13,627. They are not lost words for a decoder change to keep. Words missing at the end of messages in real use are a separate question, carried by #525.
- **No decoder change was tested.** The cause found was the input, not the decode, so there was nothing at the decoder to fix for the start of a message.

## Data

- **Phone run with 0.5 s of silence before each clip** (`lead_samples` 8,000), finished 2026-12-16: EdAcc test 6,031 segments (development and training parts), AMI 12,917, EdAcc validation 9,786, VCTK 819. Every results file has one line per clip, with no duplicates. The run resumed through 22 kills of the test process by the phone's background cleaner and several unplugs (`raw/phone.log`).
- **Exploration:** EdAcc development and training parts and AMI only.
- **Held out:** EdAcc validation and VCTK, scored once for #481 with #481's frozen settings.

## Cause

1. **Where the start words went.** Of 239 helpful start insertions on the EdAcc training part, 216 were in a clip's first message, at the start of the audio stream, and 23 in later messages.
2. **Test on the laptop** (`edge_start.py`, sherpa-ncnn greedy search with the app's shipped model, `raw/edge-start.json`). On 70 EdAcc development clips where the phone lost the first word: with no silence first, 33.5% errors and the first word right in 10, matching the phone; with 0.5 s of silence, 27.5% and 51; with 1.0 s, 28.8% and 50. On 200 random development clips as a control: 29.87%, 30.51% and 29.87%; first word right 61, 74 and 74.
3. **Confirmed on the phone at scale** (`raw/lead-baseline.log`). Silence first made 1,236 EdAcc training segments better and 952 worse, with the first word right in 2,052 against 1,586. Without silence the engine often lost the whole opening of short AMI segments: segments with empty shown text fell from 5,594 to 2,819, and those account for 8,014 of AMI's 16,307 fewer errors.
4. **Start candidates collapse with silence first** (`raw/edge-cands.log`). Helpful start insertions fell from 216 to 74 on the EdAcc training part and from 797 to 351 on AMI. End insertions stayed almost all harmful, as #285 and #382 found for beam search failing to end an utterance.

## #481 re-measured

Frozen settings unchanged (`raw/frozen.json` of #481), retrained on the new run's EdAcc training part plus AMI, with the threshold from the EdAcc folds (`raw/dev-481-lead.log`): 0.625, against 0.675 on the earlier run.

| Held-out set | Error rate before | After | Net errors (95% interval) | Better | Worse | Edits applied |
|---|---|---|---|---|---|---|
| EdAcc validation | 25.661% | 25.477% | -284 (-356 to -218) | 282 | 59 (0.60%) | 460 |
| VCTK | 4.543% | 4.512% | -2 (-6 to +0) | 1 | 0 | 1 |

Every Adopt limit on errors and harm passes, as on the earlier run (-348). Applied edits by kind and position, each scored alone (helpful / harmful / neutral, net; `raw/where-481-lead.log`): insertion inside 131 / 25 / 27, -135; substitution at start 70 / 9 / 7, -61; substitution inside 36 / 12 / 16, -39; insertion at start 35 / 6 / 10, -29; deletion at end 29 / 11 / 23, -20; others -3. On the earlier run, start insertions were 323 of 445 edits and -276 of -348.

## Used as intended

- The phone run used the app's own speech pipeline, as every earlier run did, with only the silence before each clip changed.
- The app itself primes the recogniser with 0.5 s of silence (#491) and now opens the microphone before the engine loads (#523), so speech at the start of listening reaches the engine.

## Cost

Nothing was added to the app by this spike. The silence the app feeds at the start of listening (#491) was measured in that issue, not here.

## Next avenues

1. **Words missing at the end of messages in real use** (#525): whether message boundaries are placed late or early, and whether the end of the stream is decoded fully.
2. **#481 in the app** (#489), using the re-measured settings.

## Evidence

`raw/` holds:

- the lab book;
- the phone run's results, gzipped (`lead-*.jsonl.gz`), and its log (`phone.log`);
- the laptop test of the cause (`edge-start.json`);
- the shown-text comparison with and without silence (`lead-baseline.log`);
- candidate counts (`features-lead.log`) and insertion candidates by position (`edge-cands.log`);
- #481 re-measured on development (`dev-481-lead.log`) and held out (`final-481-lead.log`), with applied edits by position (`where-481-lead.log`);
- the data behind the article "Part I: The Engine and Model" (deaftly.com), added later: EdAcc validation's references (`meta-edacc-val.jsonl.gz`), the earlier run over it without silence first (`no-lead-edacc-val.jsonl.gz`), the messages the correction model changed (`article-corrections.jsonl`) and the scores (`article-part1.json`), from `tools/research-448/article_part1.py`. The article leaves filler words out of scoring, so its error rates are lower than those here;
- checksums (`checksums.txt`). This spike downloaded nothing (`downloads.tsv` is empty).

The code is in `tools/research-448/`: `edge_start.py`, `lead_baseline.py`, `dev_481_lead.py`, `where_481_lead.py`, and the `CORR_RUN=lead` option in `common.py`. The harness change is `SpeechCorpusTest` and `run_phone_corpus.sh` on the spike branch.
