#!/usr/bin/env bash
# Runs the speech benchmark on the one connected phone. See docs/speech-benchmark.md.
set -euo pipefail
cd "$(dirname "$0")/../.."

paths="${1:-1,4}"
adb="${ADB:-adb}"
command -v "$adb" >/dev/null || adb="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb"
app=com.oneloneraven.deaftly.debug
prop() { "$adb" shell getprop "$1" | tr -d '\r'; }

model="$(prop ro.product.model)"
out="build/speech-benchmark/$(date +%Y%m%d-%H%M)-${model// /-}"
mkdir -p "$out"
{
  echo "model=$model"
  echo "soc=$(prop ro.soc.manufacturer) $(prop ro.soc.model)"
  echo "android=$(prop ro.build.version.release)"
  echo "ram_kb=$("$adb" shell head -1 /proc/meminfo | tr -dc 0-9)"
  echo "commit=$(git rev-parse --short HEAD)"
} > "$out/device.txt"

./gradlew -q :app:installDebug :app:installDebugAndroidTest -PspeechBenchmark
"$adb" exec-out run-as "$app" rm -f files/speech-benchmark.tsv
# The system sometimes stops the app mid-run, such as for a scheduled backup; the test resumes where it stopped.
for attempt in 1 2 3 4 5; do
  "$adb" shell am instrument -w \
    -e class com.oneloneraven.deaftly.speech.SpeechBenchmarkTest \
    -e speechBenchmark true -e paths "$paths" \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee -a "$out/instrument.log"
  grep -q "Process crashed" "$out/instrument.log" || break
  echo "The app was stopped (attempt $attempt); resuming." | tee -a "$out/instrument.log"
  mv "$out/instrument.log" "$out/instrument-$attempt.log"
done
grep -qs "^OK (1 test)" "$out/instrument.log" || { echo "The benchmark didn't pass: see $out/instrument*.log" >&2; exit 1; }

"$adb" exec-out run-as "$app" cat files/speech-benchmark.tsv > "$out/results.tsv"
python3 tools/speech-benchmark/report.py "$out/results.tsv" \
  app/build/generated/speechBenchmark/speech-benchmark/manifest.json "$out/device.txt" | tee "$out/summary.md"
echo "Results are in $out"
