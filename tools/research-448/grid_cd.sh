#!/usr/bin/env bash
# Spike #448: approaches C and D on the 400 dev tuning clips, every instruct model and prompt variant.
cd "$(dirname "$0")"
PY=../stt-spike/.venv/bin/python
for m in SmolLM2-135M-Instruct-Q8_0.gguf SmolLM2-135M-Instruct-Q4_K_M.gguf SmolLM-135M-Instruct.Q8_0.gguf Minueza-32M-Chat.F16.gguf; do
  for v in c0 c3 c0-ctx c3-ctx d0 d3 d8 d0-ctx d3-ctx d8-ctx; do
    $PY correct.py run "$m" "$v" tune 2>&1 | tail -1
    $PY correct.py score "$m" "$v" tune >/dev/null 2>&1
    case $v in d*)
      $PY correct.py score "$m" "$v" tune --clean >/dev/null 2>&1
      for g in 1 2 3; do $PY correct.py score "$m" "$v" tune --clean --guard=$g >/dev/null 2>&1; done;;
    esac
  done
done
echo grid done
