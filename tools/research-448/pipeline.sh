#!/usr/bin/env bash
# Spike #448: after the C/D grid, run approach A screening, then E and B on the screening clips, one at a time.
cd "$(dirname "$0")"
PY=../stt-spike/.venv/bin/python
while pgrep -f "[g]rid_cd.sh" >/dev/null; do sleep 30; done
# Wait until every screening clip has a phone result.
until "$HOME/Android/Sdk/platform-tools/adb" pull /sdcard/Android/data/com.oneloneraven.deaftly.debug/files/edacc-results.jsonl work/ >/dev/null 2>&1 &&
      $PY -c "
from rescore import rows_for, subsample
from dataset import load
import sys
have = {r['clip'] for r in load()}
from common import load_meta
sys.exit(0 if len([r for r in rows_for('screen')]) >= 1000 else 1)"; do sleep 60; done
./screen_a.sh > work/screen-a.log 2>&1
for m in SmolLM2-135M.Q8_0.gguf SmolLM2-135M-Instruct-Q8_0.gguf Minueza-32M-Base.F16.gguf pythia-160m-deduped.Q6_K.gguf; do
  $PY surprisal.py score "$m" screen > /dev/null 2>&1; $PY surprisal.py eval "$m" screen >> work/surprisal-screen.log 2>&1
done
$PY suggest.py pool-in >> work/suggest-screen.log 2>&1
(cd ../.. && SUGGESTION_POOL_IN=$PWD/tools/research-448/work/pool-in.txt SUGGESTION_POOL_OUT=$PWD/tools/research-448/work/pool-out.tsv \
  SUGGESTION_POOL_WORDS=$PWD/app/build/generated/wordLists/wordlist/british-words.tsv \
  ./gradlew -q :core:test --tests "com.oneloneraven.deaftly.core.marking.SuggestionPoolProbe" --rerun) >> work/suggest-screen.log 2>&1
$PY suggest.py run none screen >> work/suggest-screen.log 2>&1
for m in $(ls work/models); do $PY suggest.py run "$m" screen >> work/suggest-screen.log 2>&1; done
echo pipeline done >> work/screen-a.log
