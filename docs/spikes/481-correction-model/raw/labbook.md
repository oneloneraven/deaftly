# Spike #481 lab book

2026-12-13T01:20:00Z Owner's decisions: rewrite #466 first, then plan and run this spike overnight without stopping (D188); open and merge the #466 results PR (D190); run this plan without waiting for sign-off, with decision rules committed before held-out scoring (D191); our own model trained from scratch, no downloaded weights (D192); download AMI headset audio up to 10 GB and run it through the engine (D193); measure on the phone overnight, which the owner left plugged in (D194).
2026-12-13T02:00:00Z AMI headset (ihm) train files 00000, 00010, 00020, 00030, 00040 downloaded from Hugging Face (edinburghcstr/ami, CC BY 4.0), 1.57 GB; SHA-256 matched the published LFS object ids. Spread across the file list for meeting variety.
2026-12-13T02:10:00Z prepare_ami.py: 12,917 non-empty segments, 9.8 h, 19 meetings (EN2001a/b, ES2006c/d, ES2007a/b/c, IN1005/1007/1008, IS1007b/c/d, TS3005a/b, TS3011c/d, TS3012a/b), seeded random order (481). Pushed to the phone.
2026-12-13T02:18:18Z Phone harness: debug app and SpeechCorpusTest (from spike/448, unchanged) built from main at 2b81496 and installed with install -r, keeping app data. AMI run started (run_phone_ami.sh).
2026-12-13T02:30:00Z Leakage found before any training: the AMI trigram (kn.py) was built from every AMI meeting, including the 19 training meetings. It is rebuilt without them for this spike.
2026-12-13T02:35:00Z Plan written and committed before any scoring.
