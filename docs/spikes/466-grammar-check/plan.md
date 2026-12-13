# Spike #466: plan, fixed before any rule is scored on held-out data

## Question

Can rule-based grammar checking find words the app misheard that the shipped marking misses, and offer the right correction? It also covers restoring two things the engine cannot hear: possessive apostrophes and the capitals of names that are also ordinary words.

The trigram spikes (#448, #453, #455) measured how likely each word is, not whether the sentence is grammatical. This is a separate hypothesis and is tested on its own terms.

## Examples of the target errors

- A possessive with no apostrophe: "the teachers room" (teachers').
- A noun in a verb slot with no object: "it kind of hearts a bit". The verb sense needs an object ("she hearted the post").
- An article that doesn't fit the next sound: "a other", "an car".
- A verb form that doesn't fit the auxiliary: "they didn't going", "she can goes".
- Subject-verb agreement: "he don't", "they was".
- Confusable words with a grammatical tell: its/it's, there/their/they're, your/you're, then/than, "should of".
- A clause with no verb, or question word order in a statement: "would have I been".
- A name that is also an ordinary word: "peter will be back soon" against "the fire will peter out soon".

## Step 0: fix the scoring first

The research scoring (`tools/research-448/common.py`, `words()`) hides two of these:

- It strips word-final apostrophes (line 58), so "teachers'" scores as "teachers" and possessive errors are invisible.
- It removes fillers (line 59), so a mark on "um" never counts as a false alarm.

The spike adds a scoring mode that keeps apostrophes and counts any mark on a filler as a false alarm. The shipped marker's baseline is reported under both modes on the development data before any rule is written. The old mode stays for comparison with earlier spikes.

## Building blocks

Screened against ADR-0002 and the owner's boycott list (Google, Microsoft, Meta, NVIDIA and IBM). No candidate below is on the BDS consumer boycott or No Tech for Apartheid lists.

| Part | Candidate | Licence | Size | Use |
|---|---|---|---|---|
| Part-of-speech tagger | Apache OpenNLP, English UD EWT model | Apache 2.0 | About 1.1 MB model, Java library | Candidate for the phone |
| Baseline grammar checker | LanguageTool, English rules | LGPL 2.1 | Tens of MB | Laptop baseline only; its rules are a source of ideas |
| Verb lexicon | WordNet 3.0 verb senses and sentence frames ("Somebody ----s something") | WordNet licence, permissive | About 10 MB of data, reducible to a verb table | Which words are verbs, and which need an object |
| Verb lexicon | VerbNet 3.4 | VerbNet licence, permissive | A few MB | Cross-check of argument structure |
| Tagger test data | UD English EWT | CC BY-SA 4.0 | A few MB | Measuring tagger accuracy only, not shipped |

Ruled out:
- UDPipe models: CC BY-NC-SA.
- The Stanford tagger: GPL, and large.
- spaCy and NLTK taggers: Python only, and their models are trained on licensed news corpora.
- Anything from the owner's boycott list.

The tagger is trained on written text with capitals and punctuation, and the engine produces neither. Its accuracy is therefore measured on the EWT test set both as written and lowercased without punctuation, before any rule relies on it.

## Rules

Each rule marks a span and proposes one fix, which becomes the first item in the correction menu.

| Rule | Fires when | Proposed fix |
|---|---|---|
| G1 Possessive | A plural or singular noun is followed by a noun it can own, after a determiner ("my", "the", "our") | "teachers'" or "teacher's", whichever matches the noun's number |
| G2 Article | "a" before a vowel sound, or "an" before a consonant sound, using the CMU Pronouncing Dictionary already downloaded for #398 | The other article |
| G3 Verb form | A modal, "do" or "to" is followed by a verb that isn't in its base form | The base form |
| G4 Agreement | A third-person singular subject has a plural verb, or the reverse, for "be", "have" and "do" | The agreeing form |
| G5 Argument structure | A word sits in a verb slot but has no verb sense in the lexicon, or its only senses need an object and none follows | Sound-alike verbs that fit, from the existing suggester |
| G6 Confusables | its/it's, there/their/they're, your/you're, then/than, of/have after a modal, to/too, when the tags around them pick out the other word | The other word |
| G7 Missing verb or word order | A clause has no verb, or has question word order with no question | No fix; mark only |
| G8 Names | A word that is both a name and an ordinary word is tagged as a proper noun | The capitalised form |

G7 is expected to be weak on conversational speech, where fragments are normal, so it is reported but can only reach "more research".

## Data

- **Development**, used to write rules and set any thresholds:
  - EdAcc test, all 6,031 segments with phone results.
  - The AMI meeting transcripts from series ES and IS (392 per-speaker transcript files). They are cased and keep apostrophes.
  - The owner's debug recordings, as cases to read only. Never quoted, counted publicly or committed.
- **Held out**, scored once at the end:
  - EdAcc validation, 9,786 segments with phone results. It was used once by #455 to validate the veto, never for grammar.
  - The AMI meetings from series TS, EN, IN and IB (295 per-speaker transcript files).
  - VCTK, 819 clips of read speech with cased, punctuated prompts.

EdAcc's references are all capitals, so they can't measure names. They hold only 5 plural possessives in about 108,000 words. Names and possessives are therefore measured on AMI and VCTK text, where the counts are reported before scoring. AMI also has few plural possessives (about 15 in 978,000 words), so G1's plural result may be too thin to decide on.

## Measures

1. **Marking.** Each rule's marks are added to the shipped marker at Tight, and the change in errors marked and false alarms is measured on EdAcc, under the corrected scoring. Each rule's own precision (the share of its marks that fall on errors) is also reported.
2. **Fix.** The share of a rule's marks on errors where its proposed fix is the reference word.
3. **Firing on correct speech.** The rules run on the reference transcripts themselves (lowercased, without punctuation, as the engine writes). Every mark there is a false alarm on real conversational speech, reported per 1,000 words.
4. **Restoration**, for G1 and G8. Take AMI and VCTK reference text, remove possessive apostrophes and lowercase it, run the rule, and report precision and recall against the original.
5. **Tagger accuracy** on EWT test, as written and in engine form.
6. **Cost:** size and laptop speed for each part. Phone memory and speed come later, and only for anything that reaches "more research" or better.

**Baseline:** LanguageTool's default English rules on the same shown text, measured with 1 and 3.

## Outcome, on held-out data

Differences come with 95% cluster bootstrap intervals, resampling conversations (EdAcc) or meetings (AMI).

- **Marking rules (G1 to G7),** changed by the owner before held-out scoring (D182). Any rule that adds marks adds some false alarms, so the original rule ("false alarms do not go up") would have needed near-perfect precision. Instead, as in #455, each rule is compared with the shipped trade-off curve: the shipped marker recomputed at margins 0 to 2 in steps of 0.05. A rule's gain is the errors it marks above what the curve marks at the same false-alarm rate, interpolated between neighbouring margins.
  - **Adopt:** the gain's interval is above zero on EdAcc validation; VCTK's gain interval is not wholly below zero; and on correct speech (measure 3) the rule fires no more than once per 1,000 words.
  - **More research:** the gain is above zero but its interval includes zero, or the rule passes but its fix is right less than half the time.
  - **Drop:** the gain is zero or below.
- **Restoration rules (G1 and G8):** a wrong capital or apostrophe is visible harm.
  - **Adopt:** precision is at least 95% over at least 30 instances.
  - **More research:** precision is 85% to 95%, or there are fewer than 30 instances.
  - **Drop:** precision is below 85%.

Anything that changes after scoring starts goes in the lab book, with the time and the reason.

## Downloads needing approval

Under D150, VerbNet and UD EWT come from GitHub and are each well under 150 MB. These three come from elsewhere and need the owner's approval first:
- The OpenNLP English POS model, from Apache's distribution site or Maven Central.
- LanguageTool's standalone release, from languagetool.org or Maven Central.
- WordNet 3.0, from Princeton.

Each download is screened and logged in `downloads.tsv`.
