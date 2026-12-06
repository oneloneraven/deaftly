# Speech benchmark on a phone

Measures voice typing on a real phone: how fast the speech model keeps up, how
accurate it is in quiet and in noise, and how much memory the app uses. Use it
before changing the speech model or its settings, and to check a new class of
phone.

## What it runs

`SpeechBenchmarkTest` (in `app/src/androidTest`) feeds recorded clips through
the app's own `SherpaSpeechRecogniser`, 100 ms at a time, as the microphone
would, followed by 3 seconds of silence so the message ends. It runs every clip
once for each number of active search paths asked for (by default 1 and 4).

The clips are 117 sentences from VCTK, read by speakers with English, Scottish,
Northern Irish, Irish, Indian and Welsh accents, each clean and mixed
with café, station and traffic noise from DEMAND at 10 dB and 5 dB. They're a
GitHub release asset, `speech-benchmark-clips-2026-12-05`, as FLAC in a 54 MB
zip. The build downloads and checks them (SHA-256) only when asked to with
`-PspeechBenchmark`; normal builds and CI never fetch them, and the test skips
itself unless the run passes `speechBenchmark=true`. `NOTICE.md` in the zip
credits both sources (CC BY 4.0).

## Running it

1. On the phone, turn on Developer options (tap **Build number** in
   **Settings > About phone** seven times), then **USB debugging** in
   **Settings > System > Developer options**.
2. Plug it in and accept the computer's key on the phone. `adb devices` should
   list it as `device`. Only one phone can be connected.
3. From the repository root:

   ```bash
   tools/speech-benchmark/run.sh
   ```

   Pass other path counts as the first argument, such as `1,2,4`. The script
   finds `adb` on the `PATH`, then in `$ANDROID_HOME/platform-tools`, then in
   `~/Android/Sdk/platform-tools`; set `ADB` to use another.

It builds and installs the debug app and its test APK, runs the test with
`adb shell am instrument`, and pulls the results. A run of 1 and 4 paths takes
about 15 to 20 minutes on a mid-range phone; keep the screen on and the phone
cool, since thermal throttling skews the timings.

`connectedAndroidTest` isn't used because it uninstalls the app afterwards,
deleting the results before they can be pulled.

## Long-stream check

The app keeps one recogniser for a whole voice typing session, so its state
has to survive hours of audio. `SpeechLongStreamTest` feeds every benchmark
clip back to back through one recogniser and fails if messages stop coming. It
needs the same clips, and takes about 15 minutes:

```bash
./gradlew :app:installDebug :app:installDebugAndroidTest -PspeechBenchmark
```

```bash
adb shell am instrument -w -e class com.oneloneraven.deaftly.speech.SpeechLongStreamTest -e speechLongStream true com.oneloneraven.deaftly.debug.test/androidx.test.runner.AndroidJUnitRunner
```

## What it touches on the phone

It installs `com.oneloneraven.deaftly.debug` and
`com.oneloneraven.deaftly.debug.test`, alongside any release install of
Deaftly. The test writes only to the debug app's own storage: a scratch clip in
its cache and `speech-benchmark.tsv` in its files. It doesn't use the
microphone.

To clean up afterwards:

```bash
adb uninstall com.oneloneraven.deaftly.debug.test
```

```bash
adb uninstall com.oneloneraven.deaftly.debug
```

## Results

Each run writes to `build/speech-benchmark/<date>-<model>/`:

- `device.txt`: phone model, chip, Android version, RAM and the commit tested.
- `instrument.log`: the test runner's output.
- `results.tsv`: one row per clip and path count: real-time factor, slowest
  chunk, the chunk that ended each message, hypotheses offered, app memory
  (PSS) and the text.
- `summary.md`, from `tools/speech-benchmark/report.py`:

| Row | Meaning |
|---|---|
| Messages identical to 1 path | How often more paths changed nothing |
| No message sent | Clips where the recogniser never ended a message |
| Word error rate | Against the VCTK text, after the same normalising as the #382 spike |
| Hypotheses per message | Alternatives available for marking |
| Real-time factor, mean | Processing time over audio time; under 1 keeps up |
| Slowest 100 ms chunk | 95th percentile and worst; over 100 ms means audio queues up |
| Chunk that ends a message, median | Extra time spent finishing a message |
| App memory, PSS max | The app's proportional set size during the run |

Record results for a new phone in the PR or issue that needed them.
