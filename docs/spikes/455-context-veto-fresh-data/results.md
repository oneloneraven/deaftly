# Spike #455: the context veto against the shipped trade-off, on fresh data

Follows spike #453. Tests whether removing disagreement marks on words that fit their sentence is a better trade than marking less with the shipped rules, measured against the shipped trade-off curve rather than two levels, with an audiobook and a conversational word trigram, on EdAcc data not used before. The plan (`plan.md`) was committed before scoring and amended once, before any validation scoring, with the owner's agreement (D166). Every figure comes from a file in `raw/`; the scripts are `tools/research-448/veto.py`, `kn.py`, `marker.py` and `prepare_validation.py`.

## Data and reproduction

- **Validation:** the EdAcc validation split, 9,786 segments (15.3 hours) from 62 speakers in 31 conversations, none shared with EdAcc test. Run once through the shipped pipeline on the OnePlus 13; the run finished after one restart (`raw/phone-val.log`).
- **Tuning:** EdAcc test, 6,031 segments in 30 conversations. **Check:** VCTK, 819 clips.
- The offline marker reproduces the phone's spans on all 9,169 validation messages at all three levels (`raw/labbook.md`).
- **Conversational trigram:** built from the AMI meeting transcripts (CC BY 4.0) with interpolated modified Kneser-Ney smoothing: 1,052,405 words, 11,738 words of vocabulary, 478,397 three-word sequences, 5.7 MB compressed, against 34 MB for the LibriSpeech trigram.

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
| Conversational, on Tight | θ1 −1.74, θ2 1.5 | 0.95 | 0.00 |
| Conversational, on Medium | θ1 −1.67, θ2 0.25 | 1.6 | +0.10 |

## Held-out results

Differences from the shipped marker at the matched margin (vetoes) or at Tight (abbreviations), in percentage points, with 95% cluster bootstrap intervals.

| Change | Validation: false alarms | Validation: errors marked | VCTK: false alarms | VCTK: errors marked | Outcome |
|---|---|---|---|---|---|
| Curated abbreviations | −0.08 (−0.13 to −0.05) | −0.14 (−0.26 to −0.06) | 0.00 | 0.00 | More research |
| Audiobook veto, Tight | +0.01 (+0.004 to +0.02) | +0.11 (+0.01 to +0.19) | 0.00 (−0.08 to +0.06) | +0.41 (0.00 to +1.32) | Drop |
| Audiobook veto, Medium | −0.01 (−0.05 to +0.03) | +0.21 (−0.03 to +0.45) | +0.30 (−0.16 to +0.76) | +3.29 (+1.41 to +5.32) | Drop |
| Conversational veto, Tight | −0.01 (−0.03 to 0.00) | +0.03 (−0.08 to +0.13) | −0.13 (−0.43 to +0.05) | 0.00 (−1.18 to +1.17) | Drop |
| Conversational veto, Medium | −0.02 (−0.05 to +0.02) | −0.04 (−0.30 to +0.19) | +0.69 (+0.25 to +1.11) | +2.47 (+0.38 to +4.78) | Drop |

- **No veto is a better trade than the shipped margin.** The audiobook veto on Tight marked 0.11 points more errors, but at 0.015 points more false alarms, an interval above zero, which the plan's rule counts as worse. The other three gained nothing that the intervals can separate from zero. Each is dropped.
- **The conversational trigram did no better than the audiobook one,** despite matching the style of speech.
- **Curated abbreviations** removed false alarms on validation, mainly "TV" (66), "covid" (14), "etc" (13) and "Mr" (5), but also removed some marks on real errors, so it is more research under the plan. VCTK has none of these words.

## Exploratory: settings inside the gap

The best veto setting inside the gap on tuning data, compared with the straight line between the made-up-words level and margin 0. No intervals; not part of the decision.

| Veto | Tuning: errors marked over the line | Validation | VCTK |
|---|---|---|---|
| Audiobook, on Tight | −0.14 | +0.15 | +4.04 |
| Audiobook, on Medium | −0.38 | −0.10 | +2.32 |
| Conversational, on Tight | +0.25 | +0.70 | +0.41 |
| Conversational, on Medium | −1.00 | −1.32 | −0.82 |

A veto can offer marking strengths the shipped rules cannot reach, between made-up words only and margin 0. On EdAcc they sit close to the line, so they are new settings rather than better ones; the conversational trigram on Tight is the only one above it on both EdAcc sets. VCTK, read speech, gains more, but it has 243 wrong words in total, so its figures move a lot.

## What this means

#453's suggestion that the veto might beat marking less came from interpolating between two levels. Measured against the real curve, on fresh data, it does not. Our reading, not tested directly, is that the context score adds little that the engine's own score gap does not already carry. If a setting below Tight is ever wanted, a margin between 0 and 1 gives it without a language model. The curated abbreviation list is a small, cheap change whose cost is a few missed errors; whether that trade is worth it is a product decision rather than a research one.
