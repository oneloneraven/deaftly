## EdAcc, all: 6031 clips, 30 clusters, 106981 reference words (106014 everyday, 566 rare, 401 unlisted)

| | Shown (greedy) | Beam top |
|---|---|---|
| Everyday word error rate | 25.1% (21.1% to 29.1%) | 25.3% (21.4% to 29.2%) |
| Word error rate | 25.6% (21.6% to 29.5%) | 25.8% (21.9% to 29.6%) |
| Sentence error rate | 83.6% (79.9% to 86.9%) | 85.5% (82.5% to 88.2%) |
| Rare word recall | 30.4% | 31.4% |
| Unlisted word recall | 14.5% | 16.2% |

Beam top against shown: 966 clips better, 1349 worse, sign test p = 1.76e-15; everyday WER difference 95% CI -0.1% to 0.6%

No message: 1271; more than one message: 622
Real-time factor mean 0.137, p95 0.183; slowest chunk p95 65 ms, max 90 ms; PSS max 422 MB; model load median 1348 ms; last message at median 2.43 s after the audio ends

| Level | Marks | Marks on wrong words | Wrong words marked | Correct words marked | Suggestion 1 right | Top 3 right |
|---|---|---|---|---|---|---|
| UnknownWords | 1338 | 85.5% | 7.9% | 0.2% | 49/1024 (4.8%) | 67/1024 (6.5%) |
| Tight | 4574 | 72.9% | 28.6% | 2.2% | 369/2808 (13.1%) | 423/2808 (15.1%) |
| Medium | 5278 | 70.0% | 31.6% | 2.7% | 414/3099 (13.4%) | 478/3099 (15.4%) |

## EdAcc, dev: 1523 clips, 15 clusters, 25129 reference words (24882 everyday, 140 rare, 107 unlisted)

| | Shown (greedy) | Beam top |
|---|---|---|
| Everyday word error rate | 26.6% (22.8% to 30.7%) | 26.5% (23.0% to 30.5%) |
| Word error rate | 27.1% (23.3% to 31.2%) | 27.0% (23.4% to 31.1%) |
| Sentence error rate | 80.4% (77.0% to 84.8%) | 82.5% (79.1% to 87.1%) |
| Rare word recall | 28.6% | 27.1% |
| Unlisted word recall | 11.2% | 12.1% |

Beam top against shown: 257 clips better, 319 worse, sign test p = 0.011; everyday WER difference 95% CI -0.4% to 0.4%

No message: 319; more than one message: 179
Real-time factor mean 0.104, p95 0.129; slowest chunk p95 48 ms, max 69 ms; PSS max 395 MB; model load median 1276 ms; last message at median 2.42 s after the audio ends

| Level | Marks | Marks on wrong words | Wrong words marked | Correct words marked | Suggestion 1 right | Top 3 right |
|---|---|---|---|---|---|---|
| UnknownWords | 363 | 86.0% | 8.3% | 0.3% | 13/273 (4.8%) | 17/273 (6.2%) |
| Tight | 1155 | 75.2% | 28.9% | 2.2% | 83/722 (11.5%) | 95/722 (13.2%) |
| Medium | 1339 | 72.4% | 32.2% | 2.8% | 94/804 (11.7%) | 110/804 (13.7%) |

## EdAcc, test: 4508 clips, 15 clusters, 81852 reference words (81132 everyday, 426 rare, 294 unlisted)

| | Shown (greedy) | Beam top |
|---|---|---|
| Everyday word error rate | 24.7% (19.4% to 29.7%) | 25.0% (19.8% to 29.8%) |
| Word error rate | 25.1% (19.9% to 30.1%) | 25.4% (20.3% to 30.2%) |
| Sentence error rate | 84.6% (80.0% to 88.6%) | 86.4% (83.0% to 89.7%) |
| Rare word recall | 31.0% | 32.9% |
| Unlisted word recall | 15.6% | 17.7% |

Beam top against shown: 709 clips better, 1030 worse, sign test p = 1.41e-14; everyday WER difference 95% CI -0.0% to 0.8%

No message: 952; more than one message: 443
Real-time factor mean 0.149, p95 0.184; slowest chunk p95 66 ms, max 90 ms; PSS max 422 MB; model load median 1512 ms; last message at median 2.44 s after the audio ends

| Level | Marks | Marks on wrong words | Wrong words marked | Correct words marked | Suggestion 1 right | Top 3 right |
|---|---|---|---|---|---|---|
| UnknownWords | 975 | 85.3% | 7.8% | 0.2% | 36/751 (4.8%) | 50/751 (6.7%) |
| Tight | 3419 | 72.1% | 28.5% | 2.2% | 286/2086 (13.7%) | 328/2086 (15.7%) |
| Medium | 3939 | 69.2% | 31.4% | 2.7% | 320/2295 (13.9%) | 368/2295 (16.0%) |

## EdAcc, Africa speakers: 1926 clips, 5 clusters, 31167 reference words (30897 everyday, 173 rare, 97 unlisted)

| | Shown (greedy) | Beam top |
|---|---|---|
| Everyday word error rate | 31.5% (22.9% to 34.8%) | 31.4% (23.7% to 34.6%) |
| Word error rate | 31.9% (23.4% to 35.2%) | 31.8% (24.2% to 34.9%) |
| Sentence error rate | 85.9% (76.3% to 91.5%) | 87.1% (78.4% to 92.3%) |
| Rare word recall | 28.9% | 29.5% |
| Unlisted word recall | 10.3% | 12.4% |

Beam top against shown: 320 clips better, 401 worse, sign test p = 0.00286; everyday WER difference 95% CI -0.7% to 0.7%

No message: 515; more than one message: 171
Real-time factor mean 0.137, p95 0.183; slowest chunk p95 65 ms, max 77 ms; PSS max 418 MB; model load median 1351 ms; last message at median 2.44 s after the audio ends

| Level | Marks | Marks on wrong words | Wrong words marked | Correct words marked | Suggestion 1 right | Top 3 right |
|---|---|---|---|---|---|---|
| UnknownWords | 445 | 88.3% | 7.7% | 0.2% | 15/368 (4.1%) | 19/368 (5.2%) |
| Tight | 1567 | 75.4% | 29.1% | 2.7% | 126/1045 (12.1%) | 139/1045 (13.3%) |
| Medium | 1760 | 72.9% | 31.4% | 3.3% | 138/1133 (12.2%) | 154/1133 (13.6%) |

## EdAcc, Caribbean speakers: 204 clips, 2 clusters, 4777 reference words (4724 everyday, 27 rare, 26 unlisted)

| | Shown (greedy) | Beam top |
|---|---|---|
| Everyday word error rate | 26.7% (20.5% to 48.1%) | 26.1% (20.0% to 47.2%) |
| Word error rate | 27.1% (20.6% to 48.9%) | 26.6% (20.2% to 48.2%) |
| Sentence error rate | 80.9% (78.6% to 83.9%) | 82.4% (79.5% to 86.2%) |
| Rare word recall | 55.6% | 51.9% |
| Unlisted word recall | 15.4% | 15.4% |

Beam top against shown: 41 clips better, 37 worse, sign test p = 0.734; everyday WER difference 95% CI -0.8% to -0.4%

No message: 30; more than one message: 29
Real-time factor mean 0.119, p95 0.184; slowest chunk p95 65 ms, max 67 ms; PSS max 383 MB; model load median 1318 ms; last message at median 2.37 s after the audio ends

| Level | Marks | Marks on wrong words | Wrong words marked | Correct words marked | Suggestion 1 right | Top 3 right |
|---|---|---|---|---|---|---|
| UnknownWords | 78 | 87.2% | 7.5% | 0.3% | 2/57 (3.5%) | 3/57 (5.3%) |
| Tight | 244 | 79.5% | 27.4% | 2.2% | 15/162 (9.3%) | 18/162 (11.1%) |
| Medium | 282 | 76.6% | 30.9% | 2.8% | 20/179 (11.2%) | 24/179 (13.4%) |

## EdAcc, East and South East Asia speakers: 708 clips, 6 clusters, 11933 reference words (11813 everyday, 61 rare, 59 unlisted)

| | Shown (greedy) | Beam top |
|---|---|---|
| Everyday word error rate | 31.2% (18.8% to 44.1%) | 31.9% (19.3% to 44.8%) |
| Word error rate | 31.8% (19.7% to 44.4%) | 32.5% (20.3% to 45.1%) |
| Sentence error rate | 87.6% (82.6% to 90.3%) | 88.6% (82.6% to 92.0%) |
| Rare word recall | 9.8% | 9.8% |
| Unlisted word recall | 3.4% | 3.4% |

Beam top against shown: 104 clips better, 180 worse, sign test p = 7.62e-06; everyday WER difference 95% CI 0.2% to 1.1%

No message: 159; more than one message: 108
Real-time factor mean 0.144, p95 0.184; slowest chunk p95 65 ms, max 87 ms; PSS max 422 MB; model load median 1474 ms; last message at median 2.41 s after the audio ends

| Level | Marks | Marks on wrong words | Wrong words marked | Correct words marked | Suggestion 1 right | Top 3 right |
|---|---|---|---|---|---|---|
| UnknownWords | 153 | 92.2% | 6.5% | 0.1% | 8/131 (6.1%) | 12/131 (9.2%) |
| Tight | 623 | 75.9% | 27.9% | 2.8% | 47/419 (11.2%) | 61/419 (14.6%) |
| Medium | 712 | 73.0% | 30.8% | 3.5% | 51/461 (11.1%) | 65/461 (14.1%) |

## EdAcc, Europe, US and other speakers: 2284 clips, 17 clusters, 41445 reference words (41096 everyday, 210 rare, 139 unlisted)

| | Shown (greedy) | Beam top |
|---|---|---|
| Everyday word error rate | 20.6% (19.6% to 21.7%) | 20.8% (19.8% to 22.0%) |
| Word error rate | 21.0% (20.1% to 22.2%) | 21.2% (20.3% to 22.4%) |
| Sentence error rate | 82.6% (79.0% to 85.1%) | 83.8% (80.0% to 86.5%) |
| Rare word recall | 31.9% | 33.8% |
| Unlisted word recall | 17.3% | 18.0% |

Beam top against shown: 364 clips better, 483 worse, sign test p = 4.89e-05; everyday WER difference 95% CI -0.1% to 0.4%

No message: 454; more than one message: 253
Real-time factor mean 0.137, p95 0.184; slowest chunk p95 65 ms, max 74 ms; PSS max 421 MB; model load median 1346 ms; last message at median 2.44 s after the audio ends

| Level | Marks | Marks on wrong words | Wrong words marked | Correct words marked | Suggestion 1 right | Top 3 right |
|---|---|---|---|---|---|---|
| UnknownWords | 452 | 84.1% | 8.4% | 0.2% | 15/315 (4.8%) | 23/315 (7.3%) |
| Tight | 1527 | 69.6% | 28.4% | 1.8% | 127/828 (15.3%) | 149/828 (18.0%) |
| Medium | 1811 | 66.9% | 32.3% | 2.4% | 144/943 (15.3%) | 171/943 (18.1%) |

## EdAcc, South Asia speakers: 454 clips, 3 clusters, 9439 reference words (9366 everyday, 41 rare, 32 unlisted)

| | Shown (greedy) | Beam top |
|---|---|---|
| Everyday word error rate | 16.7% (7.6% to 30.8%) | 17.9% (7.4% to 31.9%) |
| Word error rate | 17.1% (8.0% to 31.1%) | 18.2% (7.8% to 32.2%) |
| Sentence error rate | 77.3% (75.9% to 90.0%) | 85.7% (85.4% to 90.0%) |
| Rare word recall | 39.0% | 41.5% |
| Unlisted word recall | 15.6% | 18.8% |

Beam top against shown: 53 clips better, 145 worse, sign test p = 4.47e-11; everyday WER difference 95% CI -0.2% to 2.1%

No message: 53; more than one message: 14
Real-time factor mean 0.141, p95 0.183; slowest chunk p95 65 ms, max 90 ms; PSS max 409 MB; model load median 1359 ms; last message at median 2.45 s after the audio ends

| Level | Marks | Marks on wrong words | Wrong words marked | Correct words marked | Suggestion 1 right | Top 3 right |
|---|---|---|---|---|---|---|
| UnknownWords | 92 | 76.1% | 9.8% | 0.3% | 5/64 (7.8%) | 5/64 (7.8%) |
| Tight | 277 | 63.2% | 27.5% | 1.6% | 27/140 (19.3%) | 28/140 (20.0%) |
| Medium | 327 | 59.9% | 31.0% | 2.0% | 32/154 (20.8%) | 33/154 (21.4%) |

## EdAcc, UK and Ireland speakers: 455 clips, 5 clusters, 8220 reference words (8118 everyday, 54 rare, 48 unlisted)

| | Shown (greedy) | Beam top |
|---|---|---|
| Everyday word error rate | 23.9% (17.8% to 29.0%) | 23.8% (18.6% to 29.1%) |
| Word error rate | 24.5% (18.1% to 29.4%) | 24.4% (18.9% to 29.4%) |
| Sentence error rate | 80.0% (74.6% to 85.4%) | 83.1% (80.7% to 88.4%) |
| Rare word recall | 33.3% | 35.2% |
| Unlisted word recall | 27.1% | 33.3% |

Beam top against shown: 84 clips better, 103 worse, sign test p = 0.188; everyday WER difference 95% CI -0.6% to 0.9%

No message: 60; more than one message: 47
Real-time factor mean 0.136, p95 0.183; slowest chunk p95 65 ms, max 75 ms; PSS max 385 MB; model load median 1343 ms; last message at median 2.44 s after the audio ends

| Level | Marks | Marks on wrong words | Wrong words marked | Correct words marked | Suggestion 1 right | Top 3 right |
|---|---|---|---|---|---|---|
| UnknownWords | 118 | 78.0% | 8.7% | 0.4% | 4/89 (4.5%) | 5/89 (5.6%) |
| Tight | 336 | 73.8% | 30.2% | 1.8% | 27/214 (12.6%) | 28/214 (13.1%) |
| Medium | 386 | 69.2% | 32.5% | 2.3% | 29/229 (12.7%) | 31/229 (13.5%) |

