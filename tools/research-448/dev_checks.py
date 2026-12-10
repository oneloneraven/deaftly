"""Spike #448: smaller checks quoted in results.md. Shown text among the beam hypotheses, the confidence gate on the
dev screening clips, tokens per message for rescoring, marking time per message, and no-message segments."""
import collections
import json

from common import summary, words
from dataset import load
from rescore import cache_path, cased, evaluate, prefix, rows_for

if __name__ == "__main__":
    rs = rows_for("screen")
    msgs = [m for r in rs for m in r["messages"]]
    inside = sum(1 for m in msgs if any(h["text"].lower() == m["text"].lower() for h in m["hypotheses"]))
    print(f"shown text among hypotheses (screen): {inside} of {len(msgs)}")
    for model in ("SmolLM2-135M-Instruct-Q8_0.gguf", "SmolLM2-135M.Q8_0.gguf"):
        cache = json.load(open(cache_path(model, True)))
        res = []
        for lam in (0.1, 0.2, 0.3, 0.5, 0.75, 1):
            for beta in (0, 0.5, 1, 2):
                for gate in (0, 0.5, 1, 2, 3, 5):
                    base, new = evaluate(rs, cache, True, lam, beta, gate)
                    harmed = sum(1 for b, n in zip(base, new) if b["exact"] and not n["exact"])
                    res.append((summary(new)["everyday_wer"], harmed, lam, beta, gate))
        res.sort()
        print(f"gate, {model}: base {summary(base)['everyday_wer']:.4f}, best {res[0]}, best with harm <= 5: "
              f"{next((x for x in res if x[1] <= 5), None)}")
    from fastlm import Model

    with Model("SmolLM2-135M-Instruct-Q8_0.gguf", n_ctx=1024) as m:
        toks = []
        for r in rs:
            p = prefix(r, True)
            for msg in r["messages"]:
                hyps = {h["text"] for h in msg["hypotheses"] if h["text"]}
                toks.append(len(m.tokenize(p, special=True)) + sum(len(m.tokenize(" " + cased(h))) for h in hyps))
    toks.sort()
    print(f"tokens per message (screen): median {toks[len(toks) // 2]}, p95 {toks[int(0.95 * len(toks))]}, max {toks[-1]}")
    rows = load()
    for part in ("vctk", "test"):
        ms = sorted(msg["mark_us"] for r in rows if r["part"] == part for msg in r["messages"])
        print(f"marking time {part}: median {ms[len(ms) // 2] / 1000:.1f} ms, p95 {ms[int(0.95 * len(ms))] / 1000:.1f} ms, "
              f"max {ms[-1] / 1000:.1f} ms over {len(ms)} messages")
    test = [r for r in rows if r["part"] == "test"]
    none = [r for r in test if not r["messages"]]
    by = collections.Counter(min(len(words(r["ref"])), 6) for r in none)
    lost, total = sum(len(words(r["ref"])) for r in none), sum(len(words(r["ref"])) for r in test)
    dur = sorted(r["audio_s"] for r in none)
    print(f"no message (test): {len(none)} of {len(test)}; by reference words (6 = 6+) {sorted(by.items())}; "
          f"{lost} of {total} reference words; median duration {dur[len(dur) // 2]:.2f} s")
