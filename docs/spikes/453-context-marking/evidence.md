# Spike #453: evidence index

| Claim | File | Produced by |
|---|---|---|
| Offline marker reproduces the phone's marks | `raw/labbook.md` | `marker.py` compared with the #448 phone results |
| Dev grids and chosen settings | `raw/context-tune.json`, `raw/context-tune.log` | `context.py tune` |
| Held-out results and intervals | `raw/context-final.json`, `raw/context-final.log` | `context.py final` |
| Shipped level reference rows | `../448-voice-typing-evidence/raw/baseline-edacc.md` | `baseline.py edacc` |
| Marks removed by X1 on test, vetoed marks on dev | `raw/labbook.md` | ad hoc queries on `marker.py` and `context.py`, recorded in the lab book |
| Trigram counts and size | `3-gram.pruned.1e-7.arpa.gz` header | LibriSpeech language model resources |
| Dev error breakdown: 45% real-word substitutions, 23% of them marked; 360 of 411 false alarms from disagreement | `raw/dev-error-breakdown.txt` | `error_breakdown.py dev` |
