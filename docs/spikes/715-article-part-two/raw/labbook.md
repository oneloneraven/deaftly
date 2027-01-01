# Issue #715: lab book

Times are UTC. Where a step was not stamped when it ran, its time is the modification time of the file it wrote, marked "file time", or the time of its commit.

| Time | Step |
|---|---|
| 2027-01-01 17:33:37 UTC (commit 414a6d09) | Plan committed, before anything was scored. |
| 2027-01-01 17:35:59 UTC (file time) | Phone runs for EdAcc validation and VCTK exported for the replay. |
| 2027-01-01 17:36:14 UTC (file time) | All 41,670 texts scored with the trigram (12 s). |
| Before the run below, time not recorded | An initial model-scoring run was stopped because too many threads were competing. It was restarted with a version that reads each message's context once, verified to give identical scores to #448's way of scoring (260 scores, largest difference 0.00000). |
| Between the export and the completed replay, time not recorded | The replay's first compile failed, and a partial run was discarded. |
| 2027-01-01 17:41:57 UTC and 2027-01-01 17:41:58 UTC (file times) | Engine score and trigram settings chosen on the tuning clips. |
| 2027-01-01 17:46:49 UTC (file time) | Replay through the app's code completed, and its output was split into replay-val.tsv.gz and replay-vctk.tsv.gz. ReplayTest.kt is kept in tools/research-448 only. |
| 2027-01-01 17:47:05 UTC (file time) | Marking scored (marking.json). Cross-checked on the marks the phone recorded (EdAcc validation, default level: 28.4% of wrong words marked, 2.05% of right words marked, 74.1% of marks on errors). |
| 2027-01-01 19:28:38 UTC and 2027-01-01 19:28:40 UTC (file times) | SmolLM2-135M-Instruct and SmolLM2-135M scoring finished, about 6,400 s each, run side by side. |
| 2027-01-01 19:29:04 to 19:29:32 UTC | base, instruct, G, K-T and K-M settings chosen on the tuning clips, three at a time. |
| 2027-01-01 19:29:49 UTC (commit d3a68845) | Tuning grids, article_part2.py and ReplayTest.kt committed, before any held-out rescoring. |
| 2027-01-01 19:29:52 UTC to 2027-01-01 19:30:06 UTC | `article_part2.py final` run once. It completed without error (rescoring.json). No setting or rule changed afterwards. |
| 2027-01-01 19:30 to 19:31 UTC | Checks: caches cover every text; the base and instruct tie on the tuning clips is a coincidence (75 of 1,000 choices differ); the marking count repeated on the phone's recorded marks; the two ways of model scoring compared again (260 scores, largest difference 0.00000). |
| 2027-01-01 19:33:08 UTC | results.md written, with examples read from the cached scores. ruff is not installed, so the Python was not linted. |
| 2027-01-01 19:34:57 UTC | Found that tuning() read untracked work files, so a clean checkout could not recompute the tuning. Published the tuning clips' context (raw/tuning-context.json) and changed tuning() to read published files only. Its rows are identical to before and all seven tuning grids came out unchanged. final was not run again. |

Nothing was downloaded. The models, corpora and phone runs were those already used by #448 and #487.
