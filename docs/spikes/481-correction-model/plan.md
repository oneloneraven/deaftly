# Spike #481: a correction model trained on the speech engine's real mistakes, plan

## Question

Can a small correction model of our own, trained on the engine's output next to what was actually said, reduce errors in the final transcript without making messages worse, at a size and speed the phone can carry?

## Why this route

#466 found that its hand-written rules, as tested, did not reduce errors after their fixes were applied. It found three causes:

1. Most grammar breaks in a transcript are acoustic garbles spanning several words.
2. A rule fires where the grammar breaks, which is often not the misheard word.
3. A fixed correction ignores what the engine heard; the engine's own alternative guesses hold the right word in some cases.

This spike tests a model that learns, from real engine output, which corrections are safe. Its candidates come from the engine's own guesses as well as grammar edits, and it weighs what the engine heard.

## Product measure (definition of done 1)

**Errors in the final transcript after the model's corrections are applied**, against the human transcript, with the same scoring as #466 (`grammar_apply.py`: lowercased, contractions expanded on both sides, verbatim references). Reported with:

- the net change in errors and the error rate before and after, with a 95% cluster bootstrap interval over conversations;
- segments made better and worse, and worse as a share of all segments.

Supporting measures, reported but never deciding: how often each applied correction is right, and how many corrections are applied per 1,000 words.

## Routes (definition of done 3)

- **Off the shelf.** Published grammatical error correction models are built on encoders that ADR-0002 rules out (BERT, ELECTRA, XLNet, RoBERTa, T5). The off-the-shelf tools available were measured before, on the same data and measure: LanguageTool (#466, adds errors) and small general language models rescoring the engine's guesses (#452). They are the comparison here; they are not rerun.
- **Our own, tested here.** A candidate-edit classifier trained from scratch:
  1. **Candidates.** For each message, every word-level difference between the shown text and each of the engine's alternative guesses (substitution, insertion, deletion, up to three words). Plus grammar edits from #466's rules (G2 articles, G3 verb forms, G6 confusables), each as a candidate rather than an automatic fix.
  2. **Features.** How many of the engine's guesses contain the edit and their score margins; whether the shipped marker marks the span, and at which level; trigram language model change for the edit; part-of-speech tags around it from the engine-form tagger (#466); edit type and length; word frequency; sound distance (#398); position in the message.
  3. **Label.** Whether applying that edit alone reduces errors against the human transcript (better), raises them (worse) or leaves them (no change, counted as not better).
  4. **Model.** Gradient-boosted decision trees (scikit-learn), small enough to export as a flat table and evaluate in Kotlin. A logistic regression on the same features is trained as a check that the trees earn their size.
  5. **Applying.** Edits are taken in order of confidence, skipping any that overlap one already taken, while confidence is above a threshold. The threshold is tuned on development data.
- **Synthetic errors.** Grammar errors generated on AMI reference text (article, verb form, confusable swaps) are added to training as a variant. They are kept only if they lower development errors.

## Ceiling (definition of done 4)

Measured on development data before any training: the error rate if every candidate that helps were applied and none that hurts (an oracle over this candidate set). It is reported next to #466's figure for picking the best whole guess (27.0% to 23.9% on single-message EdAcc test segments). If the oracle gain is small, no model on these candidates can do better, and the write-up says so.

## Data (definition of done 5)

- **Training:**
  - AMI headset audio, 12,917 segments (9.8 h, 19 meetings, CC BY 4.0), run through the app's own speech pipeline on the phone (`SpeechCorpusTest`).
  - EdAcc test conversations in the training part of a split by conversation.
- **Development:** EdAcc test conversations in the other part (about a third, by conversation, seeded). Used to pick features, the model, the synthetic-data variant and the threshold.
- **Held out, scored once:** EdAcc validation (9,786 segments), unscripted conversation in a wide range of English accents, matching the product's real use. VCTK (819 read clips) as a check that clean speech is not made worse. EdAcc validation was the held-out set for #455 and #466 too, but nothing in this spike is tuned on it.
- **Leakage guard.** The existing AMI trigram was built from every AMI meeting, including the 19 used for training, so a feature from it would have seen the training references. A trigram is rebuilt without those 19 meetings and used for every feature.

## Cost (definition of done 2)

- **Size:** the exported model, plus any data the features need that the app does not already ship (for example the tagger, 1.0 MB plus a 1.4 MB library), measured exactly.
- **Speed and memory:** if the model reaches "more research" or "adopt" on development data, the tree evaluator and features are timed on the phone (the owner's Android test device), per message, in an instrumented test over recorded features, with process memory (PSS) before and after. Otherwise laptop timings only, stated as such.

## Decision rules (definition of done 6)

On held-out EdAcc validation:

- **Adopt:** the net change in errors has a 95% interval wholly below zero; segments made worse are at most 1% of all segments and at most half the number made better; VCTK's net change interval is not wholly above zero; the added size is under 5 MB and the phone time under 20 ms per message.
- **More research:** the net change is below zero but its interval includes zero, or it passes on errors but fails a harm or cost limit.
- **Drop, for this implementation:** the net change is zero or above. A drop applies to this model, these candidates and these features; the write-up names what was not tried.

Any change to these rules is the owner's decision and is recorded in the lab book with its reason.

## Before any negative result (definition of done 7 to 12)

The write-up shows real successes and failures, finds the cause with evidence, confirms each component was used as designed (tagger on engine-form text, language model on lowercase words, model on features from the same pipeline as training), states mismatches between the data and the claim (verbatim references, AMI meetings against EdAcc conversation), records scoring checks and bugs, and names the next avenue with its cost.

## Evidence (definition of done 15)

`raw/` holds the lab book with every step, change and reason, timestamped; results files and their checksums; and every download with its source, size and SHA-256.
