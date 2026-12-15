## Marking rare words that sound like a common phrase: spike results

For #398. The scripts are in `tools/stt-spike/`: `phrases.py` (the matcher and the phrase scorer), `phrase_eval.py` (the measurements) and `edacc_run.py` (transcribing the test corpus with the shipped speech model). The downloaded data stays out of git.

### Question

Voice typing sometimes hears a common phrase as one rare word: in testing, "I need to book a table" came out as "Anita book a table". The marker doesn't flag "anita", because it's in the word list and the engine's other hypotheses agreed with it. Can the app spot a rare word that sounds like a phrase of common words, mark it, and offer the phrase?

### Decision

Don't build it. The error is real but rare in conversational speech, and when it happens the approach seldom offers the right phrase. Any setting that catches errors also marks many more correct words than it helps with. Names stay unmarked, as they are now.

### Evidence

Two sets of audio, both run through the shipped speech model (the app's sherpa-ncnn zipformer, greedy search):

- **EdAcc test split:** 9,228 segments of video calls between friends, with 149,882 reference words after normalisation, across first- and second-language varieties of English. This is the conversational speech the #382 corpus lacks.
- **The #382 corpus:** 840 VCTK read-speech clips, 6,600 words.

The method:

1. Take every word in a transcript that's in the word list at level 35 or above (rarer words have higher levels).
2. Look up its pronunciation in CMUdict and search for sequences of two or three common words (level 20 or below) whose pronunciations, joined, are close to it.
3. Score each candidate phrase with a trigram language model by how much more likely the whole sentence becomes with the phrase in place of the word. Mark the word when the best phrase beats it by a margin.

The phoneme distance treats likely blurs as cheap: flapped t/d, weak vowels, and voicing pairs.

#### 1. Can pronunciations find the phrase?

Yes. CMUdict finds sound-alike phrases quickly, and the right one is usually among them. For "anita" the candidates include "I need a" (distance 0.3) and "I need to" (0.9). For "lettuce" they include "let us" (0.0), and for "kenya" they include "can you" (0.8). Double Metaphone couldn't have done this, because it drops vowels.

The problem is that sound matching alone also finds many phrases of common words that make no sense, such as "an eat a" for "anita" at distance 0.0. Something has to rank them.

#### 2. Are SCOWL levels enough to judge likelihood?

No. The words in "an eat a" are as common as the words in "I need a", so word levels can't tell them apart. Phrase frequencies are needed.

The open source used here is the LibriSpeech pruned trigram model (OpenSLR resource 11, public domain, built from Project Gutenberg books). Two weaknesses showed up:

- **It's built from old books.** Books are full of names, so sentence-initial "anita" scores about the same as "I need to". "To book a table" is rare in pre-1925 English.
- **It penalises longer phrases.** Every extra word costs probability. Speech recognisers offset that with a per-word bonus, so the measurements below try bonuses of 0, 1 and 2.

#### 3. How often does the error happen, and does marking catch it?

Rarely. Of 1,931 errors on rare words in EdAcc, 49 have a reference that is a sound-alike phrase of two or three common words. 29 of those are contractions or compounds scored as errors ("I'm" for "I am", "anytime" for "any time"), which a reader understands. That leaves **20 to 23 genuine cases, depending on how contractions are counted, in 149,882 reference words: about 1 in 6,500 to 7,500**. Examples:

| Heard | Said |
|---|---|
| roller | roll a |
| congo | can go |
| tout | it out |
| semi | so my |
| makeup | my cup |
| sewing | so in |

The language model ranks the true phrase first for 3 of the 20 and in the top three for 7. At a margin of 1 and no bonus, it would mark 1 of the 20 with the right phrase.

The #382 read-speech corpus had none: its 7 cases were all "I'm" for "I am".

Across the settings tried on EdAcc (word level, phoneme distance budget, margin, per-word bonus):

| Rare from level | Distance | Margin | Bonus | Marked | Correct words marked | Share of all words | Errors marked | Right phrase offered |
|---|---|---|---|---|---|---|---|---|
| 50 | 0.5 | 2 | 0 | 13 | 6 | 0.004% | 7 | 1 |
| 50 | 1.0 | 2 | 0 | 81 | 34 | 0.025% | 47 | 1 |
| 50 | 1.0 | 1 | 1 | 359 | 157 | 0.113% | 202 | 2 |
| 35 | 1.0 | 2 | 1 | 691 | 438 | 0.316% | 253 | 4 |
| 35 | 1.0 | 1 | 2 | 3,191 | 2,146 | 1.547% | 1,045 | 17 |

At most, 17 offers are the right phrase, against 2,146 correct words marked. Many of the errors marked are other kinds of mishearing ("monday" for "money"), so the mark is sometimes useful even without the right phrase. But in almost every case, the phrase offered as the alternative is wrong.

The full grid is reproducible with `phrase_eval.py`.

#### 4. What would it cost on the phone?

These figures are measured on the host, not the phone, because the decision is not to build it:

- **Data:** only the pieces needed for the lookup.
  - Common words at level 20 or below, rare at 35 or above: 1.8 million n-grams, 10.5 MB gzipped as text; pronunciations 0.64 MB gzipped.
  - Common at level 10 or below, rare at 50 or above: 1.1 million n-grams, 6.1 MB; pronunciations 0.29 MB.

  A packed binary format would be smaller, but this is several times the current word list.
- **Speed:** the search and scoring per rare word, in Python on one core, has a median of 6 ms and a worst case of 3.4 s on long words. A Kotlin version would be faster, but the worst case would need a bound.

### Caveats

- **The corpus can't settle one speaker.** EdAcc shows the error is rare across many speakers. It doesn't show it's rare for any one person: one voice and phone may produce it more often. If it keeps happening in the owner's own use, recordings of those messages would show whether a narrower fix is worth it.
- **Contractions are counted as errors in the raw numbers.** The figures above separate them out by hand.
- **Correct-word counts depend on the transcripts.** EdAcc transcripts include fillers and partial words. Fillers ("um", "uh", "oh" and similar) and "ok" for "okay" are normalised before scoring.

### Screening (ADR-0002)

All three are used only for this spike, and none ships in the app.

| Dependency | Maintainer | On a list | Notes |
|---|---|---|---|
| CMUdict | Carnegie Mellon University | N | BSD-2-Clause. |
| EdAcc | University of Edinburgh | N | CC-BY-SA. Used locally for measurement only. |
| LibriSpeech language models (OpenSLR 11) | OpenSLR, from the LibriSpeech authors | N | Public domain. |

### Sources

- CMUdict: <https://github.com/cmusphinx/cmudict>
- EdAcc: Sanabria et al., "The Edinburgh International Accents of English Corpus" (ICASSP 2023), <https://arxiv.org/abs/2303.18110>
- LibriSpeech language models: <https://openslr.org/11/>
