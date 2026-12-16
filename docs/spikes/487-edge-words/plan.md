# Spike #487: keep the words the decoder drops at the start and end of messages, plan

This plan was written when the spike closed, not before it started. The spike scored no held-out data of its own: its exploration used development and training data only, and the one held-out scoring it led to was #481's, under #481's frozen plan and decision rules (owner's decisions D210 and D211, in `raw/labbook.md`).

## Question

Does the shown text lose words at the start and end of messages that the engine heard, and can the decoder keep them without making messages worse?

## Why

In #481, 80% of the correction model's applied held-out edits inserted a short word at a message edge, taken from the engine's beam guesses. The app shows the greedy decode while the guesses come from a separate beam search. If greedy drops edge words that beam search keeps, fixing that at the source could gain more than a correction model, with no added size.

## Product measure (definition of done 1)

Errors in the final transcript against the human transcript, scored as in #466 and #481 (lowercased, contractions expanded, verbatim references), with segments made better and worse.

## Cost (definition of done 2)

A decoder or endpointing change adds no model size. Any change that reached testing would be timed on the phone (OnePlus 13). None did; see `results.md`.

## Routes (definition of done 3)

- **Off the shelf:** show the beam search result outright. #285 and #382 tested this and found beam search often fails to end an utterance; it is not rerun.
- **Our own:** find where the word is lost, then change endpointing, the end of the greedy decode, or the input the engine receives.

## Ceiling (definition of done 4)

Insertion candidates from the engine's beam guesses, by position in the message, each scored alone as helpful, harmful or neutral. Helpful start and end insertions bound what keeping edge words could gain.

## Data (definition of done 5)

- **Development and training only:** EdAcc test (development and training parts of the #448 split) and AMI, from the phone corpus runs.
- **Held out:** none scored by this spike. EdAcc validation and VCTK were scored once, for #481, with #481's frozen settings.

## Decision rules (definition of done 6)

No decoder change was tested, so none was needed. Had one been, #481's rules would have applied: the net change interval wholly below zero, at most 1% of segments worse and at most half the number made better, and VCTK not made worse.
