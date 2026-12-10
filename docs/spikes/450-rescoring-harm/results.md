# Spike #450: reducing the harm and memory of language model rescoring

Follows #448, where rescoring the beam hypotheses with SmolLM2-135M-Instruct cut everyday-word errors on held-out conversation by 2.5% but harmed 1.1% of messages and needed 212 MB of memory. The plan, variants, selection rule and decision rules were committed in `plan.md` (1463ed6) before any variant was scored. Data, metrics and statistics are those of #448. Every figure below is in `raw/harm-report.txt`, produced by `harm_report.py` from the files in `raw/`.

## Choice on dev (1,000 EdAcc dev screening clips, shipped everyday WER 26.23%)

| Variant | Setting chosen | Dev everyday WER | Dev harm |
|---|---|---|---|
| G, margin | λ 0.75, β 1, δ 1 | 26.04% | 0.5% |
| K-T, inside Tight marks | λ 0.3, β 0.5, δ 0.5 | 25.58% | 0.2% |
| K-M, inside Medium marks | λ 0.5, β 1, δ 0.5 | 25.51% | 0.4% |

## Held-out test (once)

EdAcc test, 4,508 segments, shipped everyday WER 24.68%; VCTK, 819 clips, 4.44%. Intervals are 95% cluster bootstrap intervals of the difference, in points. p is the Holm-adjusted sign test across the three variants.

| 8-bit model | EdAcc test | Rel. | CI (points) | Better / worse | Harm | Holm p | VCTK | Rel. | VCTK harm |
|---|---|---|---|---|---|---|---|---|---|
| G | 24.66% | −0.1% | −0.07 to +0.03 | 177 / 164 | 0.58% | 0.52 | 3.70% | −16.6% | 0.49% |
| K-T | 24.35% | −1.3% | −0.44 to −0.20 | 406 / 266 | 0.38% | 2.2×10⁻⁷ | 4.13% | −6.9% | 0.61% |
| K-M | 24.34% | −1.4% | −0.45 to −0.19 | 448 / 305 | 0.51% | 4.2×10⁻⁷ | 3.92% | −11.7% | 0.61% |

The 4-bit model (Q4_K_M) gave the same settings' results to within 0.1 points on both sets (G 24.65%, K-T 24.36%, K-M 24.34% on EdAcc test).

**S, suggestion order** (Tight marks; text unchanged). Share of marks where tapping the first alternative lowers the message's errors:

| | Marks | Shipped order | Model order | CI of difference (points) |
|---|---|---|---|---|
| Dev screening | 737 | 25.4% | 22.5% | −4.3 to −0.6 |
| EdAcc test | 3,303 | 25.3% | 22.0% | −4.0 to −2.2 |
| VCTK | 150 | 24.0% | 23.3% | −3.4 to +1.6 |

## Decision

No-go for every variant. K-T is the only one within the harm limit on EdAcc test (0.38%), but it gives a 1.3% reduction against the 5% required. K-M sits on the harm limit (0.51%) with 1.4%. The margin removes nearly all of the gain. Reordering alternatives by the model lowers the one-tap fix rate.

Memory was not measured. The phone was not connected during this spike, and since no variant passes on accuracy, the measurement cannot change the decision.

## Found along the way

- S simulates choosing the first alternative on every Tight mark. The app does not do this: tapping a mark opens a menu of up to three alternatives and an option to keep the word, and the person chooses. In the simulation, the first alternative makes the message worse for 27.9% of marks on EdAcc test and 66.0% on VCTK, against 25.3% and 24.0% where it helps. Counted in words, errors fall slightly on EdAcc test (26 fewer across 3,303 marks) and rise on VCTK (58 more across 150 marks). The harm comes mostly from marks on words that were right: 27.9% of Tight marks on EdAcc test (72.1% are on errors, `raw/baseline-edacc.md` in #448) and most marks on VCTK (37.3% are on errors). Where the marked word is wrong, the first alternative is right for 13.7% of marks on EdAcc test and one of the three is right for 15.7%. This reflects the shipped marking and alternatives, not the language model, and is worth a look in the marking or tap-to-correct design. How people choose from the menu was not measured.
- #448 reported memory in mixed units. It is corrected there (58a52e0): MB is now 10⁶ bytes throughout.
