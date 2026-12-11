# Spike #453: plan, fixed before any variant is scored

Both shipped marking rules judge a word by the recogniser's uncertainty alone: rule 1 marks words outside the SCOWL en_GB list up to level 60, and rule 2 marks words where a beam hypothesis within a log-probability margin disagrees (1.0 at Tight, 2.0 at Medium). Neither looks at whether the word makes sense in its sentence. This spike tests whether sentence context, scored by a word trigram model, makes marking more accurate. It is exploratory: each variant ends as adopt, more research or drop.

## Data

The recorded phone results from #448: the shipped pipeline's text, beam hypotheses with scores, and marks with alternatives at each level.

- **Dev:** EdAcc dev, 1,523 segments in 15 conversations. Used for learning confusion sets and choosing settings.
- **Test:** EdAcc test, 4,508 segments in 15 other conversations, scored once.
- **Check:** VCTK with DEMAND noise, 819 clips, scored once.

## Measures

Computed by `marking()` in `tools/research-448/baseline.py`, as in the #448 baseline tables, with each variant's marks in place of the shipped ones. Words are the shown text's normalised words aligned to the reference; a shown word is wrong if it is substituted or inserted.

- **False alarms:** correct words marked, as a share of correct shown words. Tight on EdAcc test: 2.2%.
- **Errors marked:** wrong words marked, as a share of wrong shown words. Tight on EdAcc test: 28.5%.
- Also reported, not used in the outcome: marks on wrong words as a share of marks, and whether the right word is among the first 1 and 3 alternatives.

Missing words have nothing on screen to mark and are outside this spike.

## Baseline and reproduction

The baseline is the shipped Tight level. Medium is reported alongside. Before any variant is built, `TranscriptMarker` and `Suggester` are reimplemented in Python and must reproduce the phone's Tight and Medium marks and alternatives on dev for at least 99.5% of messages. Any mismatch is explained in the lab book before going on.

## Context scorer

The LibriSpeech pruned word trigram (`3-gram.pruned.1e-7.arpa.gz`, 34 MB compressed, 200,003 words, 2,451,827 pairs, 1,134,656 triples), as used in #448. A word's context score `C(w)` is the mean log-probability of the trigram windows that contain it: up to three windows, using the shown words around it, with sentence-start and sentence-end markers at the message edges. For a span of several words, the windows containing any word of the span are used. The model's size on a phone is estimated from its counts. Its memory and speed are not measured in this spike.

## Variants

- **X1, abbreviations.** Rule 1's word list adds the SCOWL en_GB abbreviation lists up to level 60. Rule 2 is unchanged.
- **X2, context veto.** Applies only to spans marked by rule 2 alone. A mark is removed when both tests pass:
  - Test 1: the shown word fits its context, `C(shown) ≥ θ1`.
  - Test 2: no alternative fits about as well, `C(shown) − max C(alternative) ≥ θ2` over every alternative the menu would show. A mark with no alternatives passes test 2.

  X2-1 uses test 1 alone, X2-2 test 2 alone, and X2 both.
- **X3, confusion sets.** From dev alignments, every pair of real words where one was heard as the other at least k times forms a confusion pair, in both directions, with k in {3, 5, 10}. An unmarked shown word with a partner is marked when `C(partner) − C(shown) ≥ θ3`. Its alternatives are its partners, in order of `C`.
- **X1+X2+X3.** All three, each with the setting chosen on its own.

Grids: θ1 in the 10th to 90th percentiles of `C(shown)` over rule-2 marks on dev, in steps of 10; θ2 and θ3 in {0, 0.25, 0.5, 1, 1.5, 2, 3}.

## Selection on dev

- **X2, X2-1, X2-2:** the setting with the lowest false-alarm rate whose errors-marked rate is no more than 1 point below Tight on dev. Ties go to the larger thresholds.
- **X3:** the setting with the highest errors-marked rate whose false-alarm rate is no more than 0.2 points above Tight on dev. Ties go to the larger k, then the larger θ3.

## Outcome, on test and VCTK

Each variant is compared with Tight on EdAcc test, using 95% cluster bootstrap intervals of the difference, resampling conversations (EdAcc) or speakers (VCTK).

| Outcome | Accuracy | Cost |
|---|---|---|
| Adopt | Better on one measure with the interval clear of zero, the other not worse (interval includes zero or better), and VCTK not worse on either | Acceptable |
| More research | Better, but the cost is too high or not measured; or one measure better and the other worse | Any |
| Drop | Neither measure better, or VCTK worse on either | Any |

X1's cost is a word list change. X2 and X3 need the trigram on the phone, whose memory and speed are not measured here, so on accuracy alone they can at best be "more research".

Anything that changes after scoring starts goes in the lab book with the time and reason.
