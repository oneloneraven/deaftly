# Issue #715: re-score the second article's figures on the corrected run, plan

Spike #487 found that the first phone run fed each clip from its first sample, so speech that starts at once lost its opening words. Spikes #382, #448 and #450 were measured on that run. This re-scores the parts of them that the article "Part II: Squiggle Whack-a-mole" relies on, on #487's run, which puts 0.5 s of silence before each clip. It is a re-measurement, not a new technique, so the methods and decision rules are those of the original spikes.

Written and committed before anything is scored.

## Data

- **Tuning:** the 1,000 EdAcc test-split clips #448 tuned on, from #487's run.
- **Held out, scored once:** EdAcc's validation split (9,786 segments) and VCTK (819 clips). #448 reported half of EdAcc's test split instead. That half has since trained the app's correction model, and Part I reports the validation split, so this uses the validation split. No rescoring setting was ever chosen on it.

## Marking and suggestions

The phone's text and hypotheses are replayed through the app's current code: correction, filler words, capitals, then marking at each level (`ReplayTest.kt`). Measures: wrong words marked, right words marked, marks on wrong words, and how often the first or any of the three suggestions is the right word.

## Rescoring

- **Models:** SmolLM2-135M and SmolLM2-135M-Instruct (8-bit), the two that reached held-out data in #448, and the LibriSpeech trigram as the reference. Also the highest engine score alone.
- **Variants:** unrestricted, with a margin, and only inside marks at the two levels (#450), for SmolLM2-135M-Instruct.
- **Settings:** λ, β and the margin are chosen again on the tuning clips, from the grids and by the rules of #448 and #450.
- **Context:** the previous message. Tuning clips keep #448's desktop transcript, because only some of their neighbours ran on the phone. Held-out segments use the phone's own text for the previous segment.
- **Product measure:** everyday word error rate after the change, with the share of messages that were right and become wrong. The starting text is the engine's own, before the app's correction model. The correction model is scored the same way beside them.

## Decision rules, unchanged from #448

Adopt only if everyday errors fall by at least 5% of their value with the 95% interval wholly below zero, at most 0.5% of messages are harmed, and it adds at most 300 ms, 150 MB of file and 200 MB of memory. Speed and memory were measured in #448 and do not depend on the run.

## Not re-scored

The choosing, rewriting, surprise and reordering approaches, the other models, the 4-bit model, and the sentence context experiments (#453, #455) keep their published results from the first run. The article says so.
