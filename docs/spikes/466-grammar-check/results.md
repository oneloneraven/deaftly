# Spike #466: rule-based grammar checking, results

Can rule-based grammar checking find words the app misheard that the shipped marking misses, and offer the right correction? Can it restore possessive apostrophes and the capitals of names that are also ordinary words? The plan is in `plan.md`; every change after scoring started is in `raw/labbook.md` with its time and reason.

## Answer

- **Marking (G1 to G7): drop, all of them.** No rule finds errors more cheaply than loosening the shipped marker to the same false-alarm rate. Where grammar breaks in a transcript, the engine was usually unsure already, so the marker has those words covered.
- **Name capitals (G8): drop under the plan's rule, but the evidence points to "more research".** On held-out meetings it capitalised 401 of 546 words correctly (73%) and found 46% of names; the bar was 85%. Two astrophysics meetings caused most of the wrong capitals ("Lyman alpha"). In the other three meeting series it was right 80% to 93% of the time, and on VCTK 14 of 14. See "What would change the name result".
- **Possessives (G1 restoration): drop.** There is little to restore: the engine already writes the apostrophe on most possessives it hears.
- **LanguageTool, the off-the-shelf baseline: drop.** On engine-style text it fires 56 times per 1,000 correct words.
- **What the spike found beyond its question:** a part-of-speech tagger trained on text written the way the engine writes it is much better on that text, and finds 73% of names rather than 18%.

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
5. **Scoring bugs fixed during development.** Contractions were split, which the tagger was not trained on. A two-word fix was compared with the reference for the wrong word only. Restoration marks inside hyphenated words were counted wrong. Each is described in the lab book. The fixes changed G2's fix rate from 0 to 3 of 10, and barely moved the rest.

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

On VCTK, G3 added 7 marks, all on correct words, and the other rules added at most one mark each.

### Why the rules don't beat the marker

- **The trade is the same as loosening the marker.** Near Tight on EdAcc test, each 0.05 step of margin adds about 1.1 errors per false alarm, counted in words. G5, the strongest rule, added 19 of each.
- **It holds per mark too.** A person dismisses marks, not words, so this was checked separately. Counting only rule marks that Tight does not already cover, G5's land on errors 50% of the time, as do the marks each margin step adds (about 50%). G2's were right 6 times in 7, too few to tell.
- **The rules find what the marker finds.** 27 of G5's 65 development marks fell on words Tight already marks.
- **The fixes fail for a structural reason.** G5 offers a common verb that sounds like the marked word and fits its neighbours. Of the 43 development marks on wrong words, the true word was a verb in only 14. In the rest the engine had garbled several words at once ("consent" for "can", "ten" for "nintendo"), which no one-word fix can repair. The app's existing alternatives and free-text entry (#472) are the right place for those corrections.

## Restoration

| Rule | Data | Capitalised or restored | Right | Precision | Found | Outcome |
|---|---|---|---|---|---|---|
| G8 Names | AMI TS, EN, IN, IB | 546 | 401 | 73.4% (55.4% to 89.8% by meeting) | 46.1% of 869 | Drop under the plan's rule |
| G8 Names | VCTK prompts | 14 | 14 | 100% | 25.0% of 56 | Fewer than 30 |
| G1 Possessives | AMI TS, EN, IN, IB | 13 | 5 | 38% | 2.1% of 242 | Drop |
| G1 Possessives | VCTK prompts | 0 | 0 | | no possessives | |

### Why G8 falls short, and what would change the name result

- **The wrong capitals are concentrated.** By series, G8 was right 51% of the time in EN, 80% in IN, 86% in TS and 93% in IB. Two EN meetings about astrophysics hold 89 of the 145 wrong capitals, and "alpha" alone 64 ("Lyman alpha forest"). Other misses are technical terms ("Penn tree-bank", "X ray") and acronyms the reference writes in capitals ("PEG", "RAM"), which #468 covers.
- **The cause is the word list, not the tagger.** G8 accepts any word SCOWL lists both as a capitalised word and an ordinary word. That includes technical and brand words as well as people's given names, the names the owner asked about (#466).
- **Untested hypothesis:** limiting G8 to given names would remove most wrong capitals. Testing it needs a given-name list and fresh held-out cased conversation, because AMI has now been used.

### Why G1 has little to do

Against EdAcc test's human transcripts, the engine wrote 57 of 97 possessives with the apostrophe, dropped only the apostrophe on 6, and wrote a different word for the rest. AMI's possessive count is unreliable as a reference, because it relies on the tagger, which reads "where's" and "name's" as possessive.

## Tagger accuracy, UD English Web Treebank test

| Model | Form | Accuracy | Names tagged as names | Name/word clashes found | Ordinary uses called names |
|---|---|---|---|---|---|
| Released | As written | 92.0% | 82.2% of 2,021 | 80.4% of 260 | 33 of 967 |
| Released | Engine form | 86.2% | 17.7% | 18.5% | 4 |
| Trained on engine form | Engine form | 91.5% | 72.6% | 63.8% | 36 |

Engine form is lowercased with punctuation and symbols removed. Contractions are kept whole with joined tags ("don't" is AUX+PART), as the released model was trained.

## Cost

- **Tagger:** 1.0 MB model, plus the OpenNLP library (1.4 MB jar). On the laptop it tags about 0.16 ms per sentence after a 0.5 s start. Phone memory and speed were not measured, because nothing reached "more research" under the plan's rules.
- **LanguageTool:** 252 MB download. Laptop only.

## Reproduction

The scripts are in `tools/research-448/`: `grammar.py` (rules), `grammar_score.py` (scoring), `grammar_run.py dev|final`, `tagger.py` with `Tag.java`, `tagger_eval.py`, `ewt.py`, and `LT.java`. The engine-form tagger is trained with OpenNLP's stock trainer:

```bash
java -cp opennlp-tools-2.5.13.jar:slf4j-api.jar opennlp.tools.cmdline.CLI POSTaggerTrainer -model engine-maxent.bin -lang en -data engine.txt -encoding UTF-8
```

`engine.txt` is UD EWT train from `ewt.py` (`sentences("train")`, then `engine_form`), one sentence per line as `word_TAG` pairs. The model is not committed, because it is derived from CC BY-SA data.

## Raw data

- `raw/labbook.md`: every step, change and reason, with times.
- `raw/dev.json`, `raw/dev.log`: development results, including the trade-off curve.
- `raw/final.json`, `raw/final.log`: held-out results.
- `raw/tagger-dev.json`, `raw/tagger-test.json`: tagger accuracy.
- `raw/downloads.tsv`: every download with its source, size and SHA-256. `raw/checksums.txt`: checksums of the result files.
