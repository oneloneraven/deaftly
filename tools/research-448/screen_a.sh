#!/usr/bin/env bash
# Spike #448: score every model's hypotheses on the screening subsample, with and without context, then tune.
cd "$(dirname "$0")"
PY=../stt-spike/.venv/bin/python
"$HOME/Android/Sdk/platform-tools/adb" pull /sdcard/Android/data/com.oneloneraven.deaftly.debug/files/edacc-results.jsonl work/ >/dev/null
for m in trigram $(ls work/models); do
  for c in "" --context; do
    $PY rescore.py score "$m" $c --rows=screen 2>/dev/null | tail -1
    $PY rescore.py tune "$m" $c --rows=screen 2>/dev/null | tail -1
  done
done
