#!/usr/bin/env bash
# Spike #481: run SpeechCorpusTest over the AMI training corpus until every clip has a result; the system can stop the app mid-run.
set -uo pipefail
log="$1"
A="${ADB:-$HOME/Android/Sdk/platform-tools/adb}"
for attempt in $(seq 1 20); do
  "$A" shell am instrument -w -e class com.oneloneraven.deaftly.speech.SpeechCorpusTest -e speechCorpus true \
    -e corpus corpus-ami -e out ami-results.jsonl \
    com.oneloneraven.deaftly.debug.test/androidx.test.runner.AndroidJUnitRunner >> "$log" 2>&1
  echo "attempt $attempt ended $(date -Is) temp=$("$A" shell dumpsys battery | grep temperature | tr -dc 0-9)" >> "$log"
  tail -5 "$log" | grep -q "^OK (1 test)" && break
done
