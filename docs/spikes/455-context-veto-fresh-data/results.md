# Spike #455: the context veto against the shipped trade-off, on fresh data

Follows spike #453. Tests whether removing disagreement marks on words that fit their sentence is a better trade than marking less with the shipped rules, measured against the shipped trade-off curve rather than two levels, with an audiobook and a conversational word trigram, on EdAcc data not used before. The plan (`plan.md`) was committed before scoring and amended once, before any validation scoring, with the owner's agreement (D166). The conversational rows were rescored after a bug fix (#464), described below. Every figure comes from a file in `raw/`; the scripts are `tools/research-448/veto.py`, `kn.py`, `marker.py` and `prepare_validation.py`.

**Note, 2026-12-16.** Spike #487 found that the phone corpus harness fed each clip from its first sample with no silence before it, so speech that starts at once lost its opening words. The absolute error rates here were measured that way and are higher than with silence first (EdAcc validation 26.36% against 25.66%; EdAcc test development part 29.37% against 28.43%). Comparisons within this spike used the same runs throughout. See `../487-edge-words/results.md`.

## Data and reproduction

- **Validation:** the EdAcc validation split, 9,786 segments (15.3 hours) from 62 speakers in 31 conversations, none shared with EdAcc test. Run once through the shipped pipeline on the OnePlus 13; the run finished after one restart (`raw/phone-val.log`).
- **Tuning:** EdAcc test, 6,031 segments in 30 conversations. **Check:** VCTK, 819 clips.
- The offline marker reproduces the phone's spans on all 9,169 validation messages at all three levels (`raw/labbook.md`).
- **Conversational trigram:** built from the AMI meeting transcripts (CC BY 4.0) with interpolated modified Kneser-Ney smoothing: 966,667 words, 12,138 words of vocabulary, 500,039 three-word sequences, 6.0 MB compressed, against 34 MB for the LibriSpeech trigram.

## Rescoring after a bug fix

The first scoring split every contraction in the AMI transcripts, which write apostrophes as `&#39;`, so the conversational trigram treated words such as "don't" and "it's" as unseen. The bug was found while reading the script for an unrelated phone test, not from the results. After the fix (#464), the trigram was rebuilt and the conversational rows were tuned and scored again with the same plan; the audiobook rows reproduced exactly. Each conversational figure below is from the rescoring; the first scoring is in `raw/labbook.md`.

## The shipped trade-off curve

The shipped marker run offline at disagreement margins from 0 to 2 (`raw/veto-final.json`).

| Setting | Validation: false alarms | Validation: errors marked | VCTK: false alarms | VCTK: errors marked |
|---|---|---|---|---|
| Made-up words only | 0.28% | 7.4% | 0.00% | 8.2% |
| Margin 0 | 1.51% | 24.1% | 0.53% | 15.6% |
| Margin 0.5 | 1.79% | 26.1% | 1.31% | 21.0% |
| Margin 1 (Tight) | 2.04% | 27.9% | 1.66% | 26.7% |
| Margin 1.5 | 2.34% | 29.9% | 2.55% | 34.6% |
| Margin 2 (Medium) | 2.64% | 31.4% | 3.44% | 39.5% |

No margin gives false alarms between the made-up-words level and margin 0: even at margin 0, the disagreement rule marks every difference from a hypothesis that scores the same as the shown text.

## Amendment before scoring

Under the original selection rule, every veto setting chosen on the tuning data fell in that gap, at about 0.9% false alarms, and was compared with the made-up-words level, a distant point. Its apparent gain of 6 to 8 points of errors marked was an artefact. The rule was changed (D166) so that settings are chosen only where the curve is measured (false alarms at or above margin 0's), and the best setting inside the gap is reported separately as exploratory (`raw/labbook.md`).

## Selection on tuning data

| Veto | Setting chosen | Matched margin | Errors marked over the matched margin |
|---|---|---|---|
| Audiobook, on Tight | θ1 −1.92, θ2 2 | 0.95 | +0.12 |
| Audiobook, on Medium | θ1 −2.21, θ2 1 | 1.65 | +0.22 |
| Conversational, on Tight | θ1 −1.68, θ2 1.5 | 0.95 | +0.05 |
| Conversational, on Medium | θ1 −1.63, θ2 0.5 | 1.65 | +0.24 |

## Held-out results

Differences from the shipped marker at the matched margin (vetoes) or at Tight (abbreviations), in percentage points, with 95% cluster bootstrap intervals.

| Change | Validation: false alarms | Validation: errors marked | VCTK: false alarms | VCTK: errors marked | Outcome |
|---|---|---|---|---|---|
| Curated abbreviations | −0.08 (−0.13 to −0.05) | −0.14 (−0.26 to −0.06) | 0.00 | 0.00 | More research |
| Audiobook veto, Tight | +0.01 (+0.004 to +0.02) | +0.11 (+0.01 to +0.19) | 0.00 (−0.08 to +0.06) | +0.41 (0.00 to +1.32) | Drop |
| Audiobook veto, Medium | −0.01 (−0.05 to +0.03) | +0.21 (−0.03 to +0.45) | +0.30 (−0.16 to +0.76) | +3.29 (+1.41 to +5.32) | Drop |
| Conversational veto, Tight | −0.01 (−0.02 to +0.005) | +0.09 (+0.01 to +0.19) | −0.08 (−0.34 to +0.06) | +0.41 (0.00 to +1.32) | More research |
| Conversational veto, Medium | −0.01 (−0.05 to +0.02) | +0.13 (−0.12 to +0.37) | +0.57 (+0.17 to +0.98) | +2.47 (+0.38 to +4.78) | Drop |

- **The conversational veto on Tight is a better trade than the shipped margin, by a small amount.** It marked 0.09 points more errors (about 1 in 1,100) with no more false alarms, and VCTK was not worse. Under the plan that is more research, not adoption, since the trigram's phone memory and speed are not measured here.
- **The other vetoes are dropped.** The audiobook veto on Tight marked 0.11 points more errors, but at 0.015 points more false alarms, an interval above zero, which the plan's rule counts as worse. The audiobook veto on Medium gained nothing the interval can separate from zero, and the conversational veto on Medium raised false alarms on VCTK.
- **The conversational trigram did better than the audiobook one on Tight,** at a sixth of the size.
- **Curated abbreviations** removed false alarms on validation, mainly "TV" (66), "covid" (14), "etc" (13) and "Mr" (5), but also removed some marks on real errors, so it is more research under the plan. VCTK has none of these words.

## Exploratory: settings inside the gap

The best veto setting inside the gap on tuning data, compared with the straight line between the made-up-words level and margin 0. No intervals; not part of the decision.

| Veto | Tuning: errors marked over the line | Validation | VCTK |
|---|---|---|---|
| Audiobook, on Tight | −0.14 | +0.15 | +4.04 |
| Audiobook, on Medium | −0.38 | −0.10 | +2.32 |
| Conversational, on Tight | +0.43 | +0.66 | +2.36 |
| Conversational, on Medium | −0.04 | −0.12 | −1.31 |

A veto can offer marking strengths the shipped rules cannot reach, between made-up words only and margin 0. On EdAcc they sit close to the line, so they are new settings rather than better ones; the conversational trigram on Tight is the only one above it on both EdAcc sets. VCTK, read speech, gains more, but it has 243 wrong words in total, so its figures move a lot.

## What this means

#453's suggestion that the veto might beat marking less came from interpolating between two levels. Measured against the real curve, on fresh data, only the conversational trigram on Tight does, and by a margin too small for anyone to notice. Our reading, not tested directly, is that the context score adds little that the engine's own score gap does not already carry. If a setting below Tight is ever wanted, a margin between 0 and 1 gives it without a language model. The curated abbreviation list is a small, cheap change whose cost is a few missed errors; whether that trade is worth it is a product decision rather than a research one.
