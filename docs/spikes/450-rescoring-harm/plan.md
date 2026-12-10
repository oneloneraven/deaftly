# Spike #450: plan, fixed before any variant is scored

Follows spike #448, which found that rescoring the beam hypotheses with SmolLM2-135M cuts everyday-word errors by 2.5% on held-out conversation but harms 1.1% of messages and needs 207 MB of memory. Data, scripts, metrics and statistics are those of #448 (`docs/spikes/448-voice-typing-evidence/results.md`).

## Model

SmolLM2-135M-Instruct with the previous segment as context, as in #448. It is chosen over the base model because the two were level on dev (25.08% against 25.06% everyday WER) and only the instruct model has a 4-bit file, which is the main route to lower memory. The 4-bit model is run on each chosen variant as well.

## Variants

All scores are `acoustic + λ·language + β·words`, with λ in {0.1, 0.2, 0.3, 0.5, 0.75, 1} and β in {0, 0.5, 1, 2}.

- **G, margin.** The shown text is replaced only if it is one of the hypotheses and the best hypothesis beats it by more than δ, with δ in {0, 0.5, 1, 2, 3, 5, 8}. Otherwise the shown text stays.
- **K, marked words only.** The shown text is replaced by the best hypothesis only if every word that differs lies inside a span the app marks, at the Tight level (K-T) or the Medium level (K-M). Insertions must fall inside or at the edge of a marked span. Each is also run with the margins of G.
- **S, suggestion order.** The shown text never changes. For each marked span, the app's alternatives are reordered by the language model's score for the message with the span replaced. Measured per mark: whether replacing the span with the first alternative lowers the message's errors (one-tap fix) or raises them (one-tap harm), for the shipped order and the model's order.

## Selection on dev (EdAcc dev screening subsample, 1,000 clips)

- **G, K-T and K-M:** among settings whose dev harm is at most 0.5% of messages, the lowest everyday WER. Ties go to the larger δ, then the smaller λ. One setting per variant goes to the test.
- **S:** λ is not needed; the single model order is tested.

## Held-out test (EdAcc test and VCTK, once)

- **G, K-T, K-M:** the #448 decision rules. Everyday WER at least 5% lower relative to shipped with the 95% cluster bootstrap interval below 0, harm at most 0.5% of messages, on EdAcc test. Sign tests across the three are Holm-corrected. VCTK must not get worse (interval of the difference not above 0).
- **S:** a go if the one-tap fix rate rises with its 95% cluster bootstrap interval above 0 and the one-tap harm rate does not rise by more than 0.5 points (upper end of its interval).
- **Memory, on the OnePlus 13:** peak RSS for the 4-bit model, and for the 8-bit model with a 512-token context, against the 200 MB limit. Rescoring reads at most 337 tokens per message on dev.

Anything that changes after scoring starts goes in the lab book with the time and reason.
