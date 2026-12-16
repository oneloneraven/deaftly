# Spike #466: rule-based grammar checking, results

Can rule-based grammar checking find words the app misheard that the shipped marking misses, and offer the right correction? Can it restore possessive apostrophes and the capitals of names that are also ordinary words? The plan is in `plan.md`; every change after scoring started is in `raw/labbook.md` with its time and reason.

This write-up follows the research spike [definition of done](../README.md), which was adopted after scoring. The verdicts cover the hand-written rules and the LanguageTool configuration as tested here, not grammar checking as an approach.

**Note, 2026-12-16.** Spike #487 found that the phone corpus harness fed each clip from its first sample with no silence before it, so speech that starts at once lost its opening words. The absolute error rates here were measured that way and are higher than with silence first (EdAcc validation 26.36% against 25.66%; EdAcc test development part 29.37% against 28.43%). Comparisons within this spike used the same runs throughout. See `../487-edge-words/results.md`.

## Answer

- **These hand-written rules, as tested, did not reduce errors in the final transcript.** Applying each rule's fixes to held-out EdAcc validation (154,087 reference words) left the error rate at 26.36% or raised it, by at most 0.02 points. G5 made 35 segments worse and 1 better. G2 removed one error net, which is noise.
- **LanguageTool, as configured here, made the transcript worse.** It added 1,098 errors with its grammar rules alone and 2,225 with its default British English rules. About 1,400 of the 2,225 come from deleting repeated words, which the verbatim references count as errors. See "Test data and assertions".
- **As marking rules, they did not beat loosening the shipped marker** to the same false-alarm rate (decision rule D182). The engine is usually already unsure where grammar breaks.
- **Name capitals (G8), as tested, did not reach the plan's 85% bar** (73% right on held-out meetings), and the cause is identified: the name list includes technical words. Two astrophysics meetings hold most of the wrong capitals. In the other three meeting series it was right 80% to 93% of the time, and on VCTK 14 of 14. This is "more research", with a concrete next step.
- **Possessive restoration (G1), as tested, had little to restore.** The engine already writes the apostrophe on most possessives it hears.
- **A finding beyond the question:** a part-of-speech tagger retrained on text written the way the engine writes it (lowercase, no punctuation) is much better on that text, and finds 73% of names rather than 18%. Any future grammar or name component should use it.

## Data

- **Development**, used to write the rules and set every threshold: EdAcc test (6,031 segments with phone results), AMI meeting series ES and IS, and UD English Web Treebank train and dev.
- **Held out**, scored once: EdAcc validation (9,786 segments), AMI series TS, EN, IN and IB, VCTK (819 clips), and UD English Web Treebank test.
- EdAcc's references are all capitals, so names and possessives are measured on AMI and VCTK text.

## Changes to the plan

All are in the lab book. The ones that change what is measured:

1. **Marking criterion (D182, decided by the owner before held-out scoring).** The plan's rule that false alarms must not rise would have needed near-perfect precision, because any added mark adds some false alarms. Rules are instead compared with the shipped trade-off curve, as in #455: the shipped marker at margins 0 to 2 in steps of 0.05. A rule's gain is the errors it marks above what the curve marks at the same false-alarm rate.
2. **Tagger.** The released OpenNLP English model was trained on cased, punctuated text, and on engine-style text it tags only 18% of names as names. A model trained with OpenNLP's stock trainer on the same treebank, lowercased with punctuation removed, replaced it (D181). Retraining on cased text reproduced the released model (91.7% against 91.6% on dev), which checks the training method.
3. **Name rate.** Wrong capitals on development data were mostly everyday words that are names in web text ("apple", "cherry", "wood"). G8 now also needs the word to be capitalised mid-sentence in at least half its uses in cased text (EWT train and AMI ES and IS, smoothed). It was tuned on AMI IS, which the counts did not include.
4. **Baseline.** LanguageTool is reported with its default British English rules, as planned, and with its grammar rules alone. The default set marks every sentence start and unknown word in lowercase, unpunctuated text.
5. **Product measure added after held-out scoring.** The plan measured marking and the fix's first suggestion, not errors in the final transcript after applying the fixes. That measure was added afterwards (`grammar_apply.py`), with no rule or setting changed, and run on development and held-out data together. It is the headline measure under the new definition of done.

## The product measure: errors after applying the fixes

Each rule's fixes are applied to every message, the messages are joined, and the segment is scored against the human transcript. Only marks that offer a fix are applied (G7 offers none). "Segments changed" counts segments whose text the rule changed.

| Rule | Segments changed | Better | Worse | Net errors | Error rate after (before 26.356%) |
|---|---|---|---|---|---|
| G1 Possessive | 3 | 0 | 1 | +2 | 26.357% |
| G2 Article | 19 | 5 | 4 | -1 | 26.355% |
| G3 Verb form | 35 | 5 | 21 | +16 | 26.366% |
| G4 Agreement | 7 | 0 | 4 | +4 | 26.358% |
| G5 Argument structure | 65 | 1 | 35 | +34 | 26.378% |
| G6 Confusables | 8 | 1 | 5 | +8 | 26.361% |
| LanguageTool, grammar rules | 1,138 | 74 | 724 | +1,098 | 27.068% |
| LanguageTool, default rules | 3,750 | 165 | 1,394 | +2,225 | 27.800% |

Held-out EdAcc validation. On development EdAcc test the pattern is the same, except G6, which removed 4 errors (3 segments better, 1 worse). On VCTK, read speech, G3 made 7 clips worse and no rule made any better. Full counts and examples: `raw/apply.json`, `raw/apply.log`.

### Examples

Successes (held-out, the rule's change, then what was said):

- G2: "go on an holiday" → "on a holiday", right.
- G3: "spent" → "spend" in "love to buy skin products"; "supports" → "support" in "I don't supports my", where the speaker said "do not want to support".
- G6: "on there phone" → "on their phone", right.
- LanguageTool: "danny elfram" → "Danny Elfman", right.

Failures:

- G2: "more of a upstairs downstairs flat" → "an upstairs". The speaker said "a upstairs"; the verbatim reference counts the correction as an error.
- G3: "there used to be a game", heard as "it was to used to be a game" → "to use to be". The engine garbled several words; changing one made it no closer.
- G3: "I just need to lay in bed" → "lie in bed". Correct standard grammar, but not what was said.
- G5: "caught up with your childhood friends", heard as "your toad it friends" → "toad it trends". The real error, "toad it" for "childhood", is next to the word the rule changed.
- G5: "I student now" → "I stint now". The marked word was right; the error was elsewhere.
- G6: "which series is your is your favourite" → "is you're is your". A repetition read as grammar.
- LanguageTool: "I mean I mean I've never been to japan" → "I mean I've never been to Japan". The speaker repeated themself; the reference keeps both.

### Why the rules don't reduce errors

- **Most grammar breaks in a transcript are acoustic garbles spanning several words.** Of G5's 43 development marks on wrong words, the true word was a verb in only 14 cases. In the rest the engine had misheard several words at once ("consent" for "can", "ten" for "nintendo"), and no one-word fix can repair that.
- **A rule fires on the symptom, not the error.** In "your toad it friends", the grammar breaks at "friends", but the misheard words are "toad it". The rule has no way to know which word the engine got wrong.
- **Speakers break grammar too.** "A upstairs", "lay in bed" and repeated words are what people said. A rule that corrects them moves the transcript away from the speech.
- **The fixes are fixed.** Each rule offers one correction chosen by hand-written logic. It cannot weigh what the engine actually heard. The engine's own alternative guesses, which do hold the right word in some of these cases, are not used.

## Before concluding: checks against the definition of done

### Used as intended

- **Tagger:** the released model was trained on cased, punctuated text, so a model retrained on engine-form text was used (change 2). Contractions are kept whole, as the model was trained.
- **LanguageTool:** run through its library with British English, on one message at a time. It expects punctuated, cased text with sentence boundaries; the engine produces none of these. Running it on text with restored punctuation and casing was not tried, and is listed as a next avenue.
- **WordNet:** G1 and G5 use each word's commonest sense, as WordNet orders them. VerbNet was downloaded and not used; G5 uses WordNet's verb frames.
- **Not done:** no rule was tested with the engine's alternative guesses as its candidate fixes, and no rule was tested on punctuated text.

### Test data and assertions

- **The references are verbatim.** EdAcc keeps repetitions, false starts and the speaker's own grammar. Any change that makes the text cleaner than what was said counts as an error. This affects LanguageTool most: about 1,400 of its 2,225 added errors come from repetition rules (word repeat +936, phrase repetition +414, "it it" +36, pronoun repetition +30). Even without them, LanguageTool's default rules still add about 800 errors. Whether the app should show what was said or a cleaned version is a product decision, and it decides whether these count as errors.
- **The measure tests the product claim** for accuracy: errors against what was said, in the text the app shows, after the change. The share of segments made worse is reported alongside.
- **EdAcc validation matches real use** in being unscripted conversation in a wide range of English accents. AMI is meeting speech, with technical vocabulary that hurt G8 (see below).

### Scoring checked

The scoring code was read against the examples above and those in `raw/`. Bugs found and fixed during development, each recorded in the lab book:

1. Contractions were split, which the tagger was not trained on.
2. A two-word fix was compared with the reference for the wrong word only. G2's fix rate went from 0 to 3 of 10.
3. Restoration marks inside hyphenated words were counted as wrong.

In the product measure, text is lowercased and contractions expanded on both sides before alignment, so casing changes and "I've"/"I have" don't count as errors. This was checked on the LanguageTool examples above.

## Marking, on held-out EdAcc validation

Each rule's marks are added to the shipped Tight marks. Points are percentage points; intervals are 95% cluster bootstrap intervals over conversations. "Correct speech" is the rule run on the reference transcripts, written as the engine writes.

| Rule | Gain over the curve | Errors marked | False alarms | Its marks on errors | Fix right | Firings per 1,000 words of correct speech (EdAcc / AMI) | Outcome |
|---|---|---|---|---|---|---|---|
| G1 Possessive | -0.010 (-0.032 to 0.000) | +0.000 | +0.002 | 2 of 4 | 0 of 2 | 0.03 / 0.02 | Drop |
| G2 Article | -0.053 (-0.148 to -0.003) | +0.047 | +0.017 | 89% | 5 of 17 | 0.19 / 0.37 | Drop |
| G3 Verb form | -0.047 (-0.158 to 0.031) | +0.063 | +0.019 | 39% | 2 of 14 | 0.14 / 0.20 | Drop |
| G4 Agreement | -0.020 (-0.062 to 0.007) | +0.005 | +0.004 | 3 of 7 | 0 of 3 | 0.06 / 0.07 | Drop |
| G5 Argument structure | -0.075 (-0.187 to 0.023) | +0.105 | +0.031 | 57% | 1 of 30 | 0.48 / 0.84 | Drop |
| G6 Confusables | -0.015 (-0.067 to 0.013) | +0.011 | +0.004 | 3 of 8 | 1 of 3 | 0.08 / 0.09 | Drop |
| G7 Word order | -0.160 (-0.329 to -0.048) | +0.016 | +0.030 | 23% | none offered | 0.11 / 0.17 | Drop |
| LanguageTool, grammar rules | outside the curve | +2.21 | +2.17 | 31% | 8% | 55.8 / 37.6 | Drop |
| LanguageTool, default rules | outside the curve | +5.53 | +7.76 | 28% | 8% | 145.4 / 145.1 | Drop |

"Drop" applies to these rules as implemented. On VCTK, G3 added 7 marks, all on correct words, and the other rules added at most one mark each.

### Why the rules don't beat the marker

- **The trade is the same as loosening the marker.** Near Tight on EdAcc test, each 0.05 step of margin adds about 1.1 errors per false alarm, counted in words. G5, the strongest rule, added 19 of each.
- **It holds per mark too.** A person dismisses marks, not words, so this was checked separately. Counting only rule marks that Tight does not already cover, G5's land on errors 50% of the time, as do the marks each margin step adds (about 50%). G2's were right 6 times in 7, too few to tell.
- **The rules find what the marker finds.** 27 of G5's 65 development marks fell on words Tight already marks.

## Restoration

| Rule | Data | Capitalised or restored | Right | Precision | Found | Outcome |
|---|---|---|---|---|---|---|
| G8 Names | AMI TS, EN, IN, IB | 546 | 401 | 73.4% (55.4% to 89.8% by meeting) | 46.1% of 869 | More research |
| G8 Names | VCTK prompts | 14 | 14 | 100% | 25.0% of 56 | Fewer than 30 |
| G1 Possessives | AMI TS, EN, IN, IB | 13 | 5 | 38% | 2.1% of 242 | Drop, as implemented |
| G1 Possessives | VCTK prompts | 0 | 0 | | no possessives | |

### Why G8 falls short

- **The wrong capitals are concentrated.** By series, G8 was right 51% of the time in EN, 80% in IN, 86% in TS and 93% in IB. Two EN meetings about astrophysics hold 89 of the 145 wrong capitals, and "alpha" alone 64 ("Lyman alpha forest"). Other misses are technical terms ("Penn tree-bank", "X ray") and acronyms the reference writes in capitals ("PEG", "RAM"), which #468 covers.
- **The cause is the word list, not the tagger.** G8 accepts any word SCOWL lists both as a capitalised word and an ordinary word. That includes technical and brand words as well as people's given names, the names the owner asked about.

### Why G1 has little to do

Against EdAcc test's human transcripts, the engine wrote 57 of 97 possessives with the apostrophe, dropped only the apostrophe on 6, and wrote a different word for the rest. AMI's possessive count is unreliable as a reference, because it relies on the tagger, which reads "where's" and "name's" as possessive.

## Tagger accuracy, UD English Web Treebank test

| Model | Form | Accuracy | Names tagged as names | Name/word clashes found | Ordinary uses called names |
|---|---|---|---|---|---|
| Released | As written | 92.0% | 82.2% of 2,021 | 80.4% of 260 | 33 of 967 |
| Released | Engine form | 86.2% | 17.7% | 18.5% | 4 |
| Trained on engine form | Engine form | 91.5% | 72.6% | 63.8% | 36 |

Engine form is lowercased with punctuation and symbols removed. Contractions are kept whole with joined tags ("don't" is AUX+PART), as the released model was trained.

## Ceiling

On single-message segments, choosing the best of the engine's own guesses every time would take EdAcc test from 27.0% to 23.9% and VCTK from 4.3% to 2.7%. A method that only picks among the engine's guesses can remove at most about 11% of conversational errors. A method that also writes words the engine never guessed has no such limit, but has to be right without the audio.

## Cost

- **Tagger:** 1.0 MB model, plus the OpenNLP library (1.4 MB jar). On the laptop it tags about 0.16 ms per sentence after a 0.5 s start. Phone memory and speed were not measured.
- **LanguageTool:** 252 MB download. Laptop only; too large for the app as tested.

## Next avenues

1. **A correction model of our own, trained on the engine's real mistakes (#481).** It learns from engine output next to the human transcript when a change is safe, and chooses among the engine's alternative guesses as well as grammar edits. This addresses the main causes above: one-word fixes for multi-word garbles, firing on the symptom rather than the misheard word, and fixed corrections that ignore what the engine heard. Cost: running training audio through the engine on the phone overnight, and a small model trained on the laptop.
2. **Given names only for G8.** Limit G8 to a given-name list, and score on fresh cased conversation, since AMI has now been used. Cost: a name list download and a cased held-out set.
3. **LanguageTool on restored punctuation and casing.** It was designed for written text. Cost: a punctuation step first, which is its own component.
4. **Verbatim or clean text.** Whether the transcript should keep repetitions and the speaker's own grammar is a product decision. If clean text is wanted, the measure needs references edited to match, and the repetition and grammar fixes should be rescored.

## Reproduction

The scripts are in `tools/research-448/`: `grammar.py` (rules), `grammar_score.py` (scoring), `grammar_run.py dev|final`, `grammar_apply.py` (errors after applying fixes), `tagger.py` with `Tag.java`, `tagger_eval.py`, `ewt.py`, and `LT.java`. The engine-form tagger is trained with OpenNLP's stock trainer:

```bash
java -cp opennlp-tools-2.5.13.jar:slf4j-api.jar opennlp.tools.cmdline.CLI POSTaggerTrainer -model engine-maxent.bin -lang en -data engine.txt -encoding UTF-8
```

`engine.txt` is UD EWT train from `ewt.py` (`sentences("train")`, then `engine_form`), one sentence per line as `word_TAG` pairs. The model is not committed, because it is derived from CC BY-SA data.

## Raw data

- `raw/labbook.md`: every step, change and reason, with times.
- `raw/dev.json`, `raw/dev.log`: development results, including the trade-off curve.
- `raw/final.json`, `raw/final.log`: held-out results.
- `raw/apply.json`, `raw/apply.log`: errors after applying each rule's fixes, with examples.
- `raw/tagger-dev.json`, `raw/tagger-test.json`: tagger accuracy.
- `raw/downloads.tsv`: every download with its source, size and SHA-256. `raw/checksums.txt`: checksums of the result files.
