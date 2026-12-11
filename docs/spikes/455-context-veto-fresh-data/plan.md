# Spike #455: plan, fixed before any variant is scored on the validation split

Follows spike #453. There, a context veto that removes disagreement marks on words that fit their sentence cut false alarms and also cut errors marked. An exploratory reading suggested it may be a better trade than marking less with the shipped rules, but that rested on interpolating between two shipped levels, used an audiobook language model, and EdAcc test has now been used. This spike measures the shipped trade-off directly, adds a conversational language model, and evaluates on data not used before.

## Data

- **Tuning:** EdAcc test, all 6,031 segments with phone results (both halves used in #453), in 30 conversations.
- **Held out:** the EdAcc validation split, run once through the shipped pipeline on the OnePlus 13 with the #448 harness (`SpeechCorpusTest`), whose app code is identical to main. Speaker overlap with EdAcc test is checked and reported before scoring.
- **Check:** VCTK, 819 clips, as in #453.

The marker and measures are those of #453: `marker.py`, which reproduced every phone mark, and `marking()` in `baseline.py`. False alarms are correct words marked as a share of correct words; errors marked are wrong words marked as a share of wrong words. The reproduction check is repeated on the validation split before scoring.

## Shipped trade-off curve

The shipped marker run offline with the disagreement margin from 0 to 2 in steps of 0.05, plus the made-up-words level (no disagreement rule). Tight is margin 1 and Medium margin 2. This is the reference every veto is compared with.

## Language models

- **Audiobook:** the LibriSpeech pruned trigram, as in #453.
- **Conversational:** a word trigram with interpolated modified Kneser-Ney smoothing, built by our own script from the AMI meeting corpus manual transcripts (`ami_public_manual_1.6.2.zip`, CC BY 4.0). Words are lowercased, punctuation and non-word sounds are dropped, and each speaker's words are split into sentences at sentence-ending punctuation. Unseen words get a fixed log10 probability of −7. Its counts and file size are reported.

The context score is that of #453: the mean log10 probability of the trigram windows containing the word.

## Variants

- **V1, curated abbreviations.** Rule 1's word list adds this fixed list, chosen from general knowledge and the made-up-word false alarms on the tuning data: tv, tvs, uk, usa, mr, mrs, ms, dr, covid, cv, cd, cds, dvd, bbc, nhs, gp, eu, fbi, pc, dj, diy, etc, vs, pm, rpg, fps, app, apps, tech, hr, ceo, ai, sms, atm. Rule 2 is unchanged.
- **V2, veto with the audiobook trigram,** applied to the Tight level (VT) and to the Medium level (VM).
- **V3, veto with the conversational trigram,** applied to Tight (VT) and Medium (VM).

The veto is that of #453: a span marked only by disagreement is removed when `C(shown) ≥ θ1` and `C(shown) − max C(alternative) ≥ θ2`, over the phone's recorded alternatives; a span with no alternatives passes the second test.

## Matched comparison

A veto is a better trade than the shipped rules if, at the same false-alarm rate, it marks more errors. For each veto setting, the **matched margin** is the shipped margin on the 0.05 grid whose false-alarm rate on the tuning data is closest to the veto's.

Selection on tuning data, per variant and level: the (θ1, θ2) that maximises errors marked by the veto minus errors marked at its matched margin, with θ1 at the 10th to 90th percentiles of `C(shown)` over disagreement-only marks and θ2 in {−1, −0.5, 0, 0.25, 0.5, 1, 1.5, 2, 3}. Ties go to the larger thresholds. The chosen setting and its matched margin are then fixed.

## Outcome, on the validation split

Differences with 95% cluster bootstrap intervals, resampling speakers' conversations.

- **Vetoes:** compared with the shipped marker at the matched margin. Better if errors marked are higher with the interval above zero and false alarms are not higher (interval includes zero or below), and VCTK is not worse on either measure against the same matched margin. A better veto is "more research", since the trigram's phone memory and speed are not measured here; otherwise it is dropped.
- **V1:** compared with Tight, with the #453 rules: adopt if better on one measure with the interval clear of zero, not worse on the other, and VCTK not worse; more research if one is better and the other worse; drop if neither is better.
- The curve itself is reported for both data sets.

Anything that changes after scoring starts goes in the lab book with the time and reason.

## Amendment, 11 December 2026, before any scoring on the validation split

Tuning showed the shipped curve has a gap: no margin gives false alarms between the made-up-words level (0.24%) and margin 0 (1.64%). Every veto setting selected under the rule above landed in that gap and was matched to the made-up-words level, a distant point, so its gain was an artefact. With the owner's agreement (D166), selection is restricted to veto settings whose false-alarm rate on the tuning data is at least that of margin 0, and the matched margin is taken from the 0 to 2 grid only. The best setting inside the gap is reported separately as exploratory, against the straight line between the made-up-words level and margin 0, without an interval.
