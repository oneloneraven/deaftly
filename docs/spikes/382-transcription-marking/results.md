## Marking words that voice typing may have got wrong: spike results

For #382. The spike code (beam search in `speech_jni.cpp`, an n-best log, and an instrumented test) stayed on an unmerged `spike/` branch. The scoring scripts are in `tools/marking-spike/`.

### Question

When voice typing mishears a word, can the app mark it and offer likely alternatives? In testing, "book" came out as "bouque". A deaf reader can't sound that out, and a familiar wrong word is easier to work out than an invented spelling.

### Decision

Build it, as Transcription marking (#385). A word is marked when either of these holds:

- **It isn't in an English word list.** This catches the invented spellings, which are the problem that prompted the spike, and it marked no correct words in testing.
- **The engine's other hypotheses disagree at that word,** with a score close enough to the best one. This catches some real-word errors ("morning" for "warning"), at the cost of some correct words being marked.

Tapping a marked word offers the engine's own alternative first, then real words that sound alike, most common first. How much gets marked is a user setting with four levels (0 to 3); level 2 is the default.

Beam search is a prerequisite with one blocker: at 4 active paths it failed to end 5% of utterances (see question 4). That has to be fixed first.

Not recommended:

- **A small language model as a second pass.** Four models fixed one error between them.
- **The engine's alternatives as the main fix.** They are near-copies of the best hypothesis and rarely hold the right word.

### Evidence

Two sets of audio:

- **The owner's own speech:** 12 scripted sentences read into Side by side on a OnePlus 13, giving 15 messages with 8 misheard words or phrases. The recordings and transcripts stay out of git.
- **The #383 corpus:** 819 VCTK clips from 20 speakers, clean and with DEMAND noise at 5 and 10 dB, run on the same phone with beam search at 4 active paths. The log is `raw/phone-4-paths.log`.

#### 1. Do the other hypotheses offer useful alternatives?

Rarely. In the owner's messages, the second hypothesis held the right word for 2 of the 8 errors ("can i book" for "kind of book", "council" for "counsel"). Most alternatives differ only in a trailing word or a spelling variant. The engine can't propose a word it never learnt, so names, places and unusual words ("Okonkwo", "Loughborough", "garni") never appear.

#### 2. Is disagreement a usable signal?

Yes, with a threshold. A word is marked when a hypothesis within *m* log-probability of the best one has a different word there. On the 819 clips (256 errors, 5,873 correct words):

| Threshold *m* | Errors marked | Correct words marked | Marks that are errors |
|---|---|---|---|
| 0.5 | 10% | 0.7% | 38% |
| 1 | 21% | 1.2% | 43% |
| 2 | 39% | 2.8% | 38% |
| 3 | 51% | 5.0% | 31% |
| 5 | 61% | 8.3% | 24% |
| No limit | 61% | 9.5% | 22% |

Adding the word list check raises errors marked at *m* = 1 from 21% to 25%, without marking any more correct words. In the owner's messages, disagreement and the word list together marked 7 of the 8 errors.

#### 3. Does a word list help?

Yes, for invented spellings, and it never marks a correct word. Using an en_GB word list derived from SCOWL:

- **Owner's messages:** it marked all 5 invented spellings ("bouque"-style errors such as "ghany", "luffborough", "ockon kwo") and 1 correct word, the place name "Peckham". It can't see real-word errors ("I like" for "I'd like", "counsel tax").
- **Corpus:** it marked 27 of 261 errors (10%) and 0 of 6,304 correct words. Most errors on read speech are real words. 16 more "errors" were US spellings ("color", "recognize"), which should be converted to British spelling rather than marked.

**Suggestions** for a marked word come from real words with the same Double Metaphone code or within two edits, ranked by sound match, then by commonness (SCOWL size level), then by edit distance:

| Heard | Ranked by spelling only | Ranked by sound, then commonness |
|---|---|---|
| bouque (book) | bougie, pique, boche | book, bug, back |
| gimmo (game) | gimme, gamma, gumma | game, come, came |
| cott (cut) | cot, coth, coat | cut, code, cat |
| petul (petrol) | petal, betel, pedal | bottle, badly, pedal |

On the corpus, the right word was in the top 3 for 6 of 21 marked single-word errors (4 when ranked by spelling only). Badly garbled words ("azeal" for "will deal") can't be recovered from spelling or sound.

#### 4. What does beam search cost?

Accuracy and speed are close, but beam search often failed to end an utterance. The same 819 clips were run on the phone (OnePlus 13, 2 threads) at 1 active path (greedy search, as shipped) and 4, each clip followed by 3 seconds of silence.

| | 1 path (shipped) | 4 paths |
|---|---|---|
| Clips with no message after 3 s of silence | 1 | 40 |
| Word error rate, all clips | 5.4% | 9.8% |
| Word error rate, the 778 clips both transcribed | 5.5% | 5.6% |
| Extra words inserted, same 778 clips | 29 | 43 |
| Real-time factor, mean | 0.096 | 0.107 |
| Slowest 20 ms chunk, 95th percentile | 44 ms | 93 ms |
| Slowest 20 ms chunk, worst | 90 ms | 348 ms |

- **Beam search costs about 11% more processing,** with occasional slow chunks. That is affordable.
- **It doesn't make recognition worse** when it produces a message.
- **It often keeps an utterance open.** In 40 clips (5%) no message was sent within 3 seconds of silence, against 1 with greedy search. Many other messages gained a trailing word that wasn't said ("and", "i"). Our reading, not yet confirmed in the code: some hypotheses keep adding tokens in silence, which stops the trailing-silence endpoint rule from firing. This must be fixed before beam search ships, and it is the same family of problem as the runaway below.

#### A small language model as a second pass

Four small instruction models on llama.cpp were given the best hypothesis and its alternatives for the owner's 15 messages, with an instruction to fix only clearly wrong words. Desktop CPU, 4 threads.

| Model | Size | Word errors (14 before) | Fixed | Median per message |
|---|---|---|---|---|
| Qwen3 0.6B, Q8 | 639 MB | 14 | 0 | 0.5 s |
| Qwen3 1.7B, Q8 | 1.8 GB | 19 | 1 | 1.6 s |
| SmolLM2 360M, Q8 | 386 MB | 271 (repeated the prompt) | 0 | 0.8 s |
| SmolLM2 1.7B, Q4_K_M | 1.06 GB | 15 | 1 | 0.9 s |

The one fix was "counsel tax" to "council tax". None recovered a name, a place or "I'd like". Models this size are too large for the benefit, and larger ones won't fit the latency budget on a phone.

### Found along the way

With 4 active paths and one recogniser fed clip after clip, café noise once kept an utterance open until it degenerated into a repeated token ("dededede…") hundreds of characters long. The measurement run then used a fresh recogniser per clip. Together with the missed endpoints above, this points at beam search in silence. Both need fixing before beam search ships.

### Screening (ADR-0002)

| Dependency | Maintainer | On a list | Note |
|---|---|---|---|
| SCOWL word lists | Kevin Atkinson (individual) | N | Permissive: notice-preserving terms from Kevin Atkinson, Ispell and WordNet, plus public domain sources. The notices must ship with the app. |
| Double Metaphone (Apache Commons Codec, or our own implementation) | Apache Software Foundation | N | Apache-2.0 |
| Qwen3 | Alibaba | N | Not taken forward |
| SmolLM2 | Hugging Face | N | Not taken forward |
| llama.cpp | ggml-org | N | Not taken forward |

### Raw data

`raw/phone-4-paths.log` holds every n-best list from the corpus run at 4 active paths. `raw/phone-1-path.log` holds the same run at 1 path, with no alternatives.
