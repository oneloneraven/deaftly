#!/usr/bin/env bash
# Spike #487: run SpeechCorpusTest over several corpora until every clip has a result, surviving the phone being unplugged.
# Usage: run_phone_corpus.sh JOBS LOG [LEAD_SECONDS]
#   JOBS: one job per line, "corpus-folder manifest-file results-file", folders relative to the app's external files.
#   Touch LOG.stop to end the run after the current attempt.
#   am instrument force-stops the app before it starts, so a run orphaned by unplugging cannot write alongside a new one.
set -uo pipefail
jobs_file="$1"
log="$2"
lead="${3:-0.5}"
A="${ADB:-$HOME/Android/Sdk/platform-tools/adb}"
APP=com.oneloneraven.deaftly.debug
FILES=/sdcard/Android/data/$APP/files
note() { echo "$(date -Is) $*" >> "$log"; }

count() { "$A" shell "cat $FILES/$1 2>/dev/null | wc -l" 2>/dev/null | tr -dc 0-9; }

exec 3< "$jobs_file"
while read -r corpus manifest out <&3; do
  [ -z "$corpus" ] && continue
  while true; do
    [ -e "$log.stop" ] && { note "stop file found"; exit 0; }
    "$A" wait-for-device
    total=$(count "$corpus/$manifest")
    note "$out: starting, $(count "$out") of $total done"
    "$A" shell am instrument -w -e class com.oneloneraven.deaftly.speech.SpeechCorpusTest -e speechCorpus true \
      -e corpus "$corpus" -e manifest "$manifest" -e out "$out" -e leadSilence "$lead" \
      $APP.test/androidx.test.runner.AndroidJUnitRunner >> "$log" 2>&1
    note "$out: attempt ended, temperature $("$A" shell dumpsys battery 2>/dev/null | grep temperature | tr -dc 0-9)"
    done_now=$(count "$out")
    if tail -5 "$log" | grep -q "^OK (1 test)" && [ "${done_now:-0}" -ge "${total:-1}" ]; then
      note "$out: complete, $done_now lines"
      break
    fi
    sleep 30
  done
done
note "all jobs complete"
