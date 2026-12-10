# Evidence index

Commands run from `tools/research-448/` with `../stt-spike/.venv/bin/python`. Inputs are the #448 phone results and cached language model scores in `tools/research-448/work/` (git-ignored); the phone results are also in `docs/spikes/448-voice-typing-evidence/raw/`.

| Claim | Evidence | Command |
|---|---|---|
| Plan fixed before scoring | `plan.md`, commit 1463ed6 at 11:12Z; first scoring 11:13Z in the #448 lab book | |
| Dev grids and chosen settings | `raw/harm-tune-SmolLM2-135M-Instruct-Q8_0.gguf.json` | `harm.py tune SmolLM2-135M-Instruct-Q8_0.gguf` |
| Held-out results, 8-bit and 4-bit | `raw/harm-final-log.jsonl` | `harm.py final MODEL` (4-bit test and VCTK scores first: `rescore.py score SmolLM2-135M-Instruct-Q4_K_M.gguf --context --rows=final`) |
| Suggestion order | `raw/harm-suggest-*.json` | `harm.py suggest SmolLM2-135M-Instruct-Q8_0.gguf screen|test|vctk` |
| Holm correction, decisions and every figure in `results.md` | `raw/harm-report.txt` | `harm_report.py` |
| Changes and decisions during the work | `docs/spikes/448-voice-typing-evidence/raw/labbook.md`, entries from 11:12Z | |
