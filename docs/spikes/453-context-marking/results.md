# Spike #453: sentence context to reduce false and missed marks

Tests whether a word trigram model's view of a word's sentence context makes marking more accurate, against the shipped Tight level. The plan (`plan.md`) was committed before any variant was scored. Every figure comes from a file in `raw/`; the scripts are `tools/research-448/marker.py` and `tools/research-448/context.py`.

## Reproduction

`marker.py` reimplements the shipped marker and reproduces the phone's UnknownWords, Tight and Medium spans for every message: 1,494 on EdAcc dev, 4,254 on EdAcc test and 818 on VCTK. The suggester was not reimplemented, which narrows the plan: X2 only removes marks and uses the phone's recorded alternatives, and X3's alternatives are its confusion partners (`raw/labbook.md`).

## Selection on dev

| Variant | Setting chosen | False alarms | Errors marked |
|---|---|---|---|
| Shipped Tight | | 2.16% | 28.9% |
| X2, both tests | θ1 −1.93 (90th percentile), θ2 0.25 | 1.91% | 27.9% |
| X2-1, test 1 alone | none: every setting lost more than 1 point of errors marked | | |
| X2-2, test 2 alone | θ2 1.5 | 2.04% | 28.2% |
| X3, confusion sets | k 10 (2 pairs), θ3 0.5 | 2.35% | 29.3% |

Larger confusion sets marked many more errors but far more correct words: with k 3 (73 pairs) and θ3 1, errors marked rose to 30.3% and false alarms to 3.1% (`raw/context-tune.json`).

## Held-out results

Differences from shipped Tight in percentage points, with 95% cluster bootstrap intervals.

| Variant | EdAcc test: false alarms | EdAcc test: errors marked | VCTK: false alarms | VCTK: errors marked | Outcome |
|---|---|---|---|---|---|
| Shipped Tight | 2.15% | 28.5% | 1.66% | 26.7% | |
| X1 | −0.10 (−0.13 to −0.07) | −0.22 (−0.37 to −0.13) | 0.00 | 0.00 | More research |
| X2 | −0.17 (−0.22 to −0.12) | −1.20 (−1.68 to −0.75) | −0.48 (−1.16 to 0.00) | −1.65 (−3.70 to 0.00) | More research |
| X2-2 | −0.14 (−0.25 to −0.06) | −1.33 (−1.59 to −0.97) | −0.03 (−0.10 to 0.00) | −0.82 (−2.68 to 0.00) | More research |
| X3 | +0.15 (+0.11 to +0.19) | +0.51 (+0.36 to +0.79) | 0.00 | 0.00 | More research |
| X1+X2+X3 | −0.12 (−0.17 to −0.06) | −0.91 (−1.48 to −0.39) | −0.48 (−1.16 to 0.00) | −1.65 (−3.70 to 0.00) | More research |

Every variant improved one measure and worsened the other, which the plan's rules class as more research. None is adopted and none is dropped. The share of marks on wrong words rose from 72.1% to 73.1% with X2 and fell to 70.6% with X3. Whether the right word is among the first 3 alternatives barely changed (15.7% to 15.8% to 16.1%).

## Exploratory reading, not fixed before scoring

- **Trade-off against the shipped levels.** Every variant moves along a trade-off: fewer marks mean fewer false alarms and fewer errors marked. The shipped levels give a reference on EdAcc test. From UnknownWords to Tight, each extra point of false alarms brings 10.4 points of errors marked (0.2% to 2.2%, 7.8% to 28.5%); from Tight to Medium, 5.8 points (2.2% to 2.7%, 28.5% to 31.4%). X2 gives up 7.1 points of errors marked per point of false alarms removed, and X2-2 9.5, both less than the 10.4 of the shipped curve below Tight, so X2 may be a better trade than marking less with the shipped rules. X3 gains 3.4 points per point added, less than the 5.8 of moving to Medium, so it is a worse trade than the shipped Medium level. The shipped curve between levels is interpolated, not measured.
- **X2 removes the marks it was meant to.** On dev, vetoed marks include "I know one **thing**", "that makes **me** sad" and "once or twice a **week**", where the alternatives (*things / think / tying*, *them / him / my*, *weeks / age / ago*) fit worse. It also removes marks on real errors whose shown word reads well.
- **Test 1 alone does not separate errors from correct words.** A wrong word that reads well is as common as a correct one, which is why X2-1 failed on dev.
- **X1 needs a curated list.** On test it removed 84 marks: "tv" 22 times and "covid" 14 times, which the references also write, but also fragments that SCOWL lists as abbreviations ("sci", "da", "sta", "gu", "diam", "ga") on words that were wrong. A short list of real abbreviations would keep the first and lose the second.
- **The trigram was built from audiobooks.** Conversation may be under-represented. This spike did not test another model.

## Cost

X1 is a word list change. X2 and X3 need the trigram on the phone: 34 MB as a compressed ARPA file with 200,003 words, 2,451,827 pairs and 1,134,656 triples. Its size in a compact format, its memory and its speed were not measured.

## Next, if pursued

- Measure the shipped trade-off curve directly by running the disagreement margin between 0 and 2, so variants are compared with real settings rather than an interpolation.
- Test X2 against that curve, with a conversational n-gram model as well as the audiobook one.
- Replace X1's full SCOWL abbreviation lists with a curated list and test it on new data, since EdAcc test has now been used.
