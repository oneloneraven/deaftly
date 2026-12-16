# Model card: Deaftly correction model

## What it does

After the speech engine finishes a message, the model looks at the engine's own alternative guesses. For each word-level difference between the shown text and a guess, up to three words, it estimates the chance that making that change reduces errors. Changes with a chance of 0.625 or more are applied, most confident first, skipping any that overlap one already taken.

## How it is built

- **Model:** 200 gradient-boosted decision trees over 31 features, such as how many guesses hold the change, their scores, the marks on the words, position in the message, and a word trigram's view of the text before and after.
- **Word trigram:** interpolated modified Kneser-Ney over the AMI meeting transcripts, without the 19 meetings used for training, keeping word triples seen more than once.
- **Training data:** the engine's output in the app on EdAcc test conversations (training part) and AMI headset audio, with 0.5 s of silence before each clip.

## How it was measured

On held-out EdAcc validation, 9,786 segments of unscripted conversation in many English accents, errors fell from 25.661% to 25.477%: 284 fewer net (95% interval 218 to 356 fewer), 282 segments better, 59 worse (0.60%). On VCTK read speech it applied one change, which helped. The full write-up is spike #481 and its re-measure in #487.

## Limits

- It was trained and measured on text in British spelling. Other spellings are mapped to British before the model reads them; it has not been measured on other varieties.
- The references count "yeah", fillers and repeated words, so part of the measured gain restores words a reader may not need.
- It can only choose among the engine's own guesses. About one segment in 170 is made worse.
