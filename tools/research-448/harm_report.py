"""Spike #450: the held-out results of harm.py, with Holm-corrected sign tests and the plan's decision rules."""
import json

from common import WORK

HARM_LIMIT, REL = 0.005, -0.05

for line in open(WORK / "harm-final-log.jsonl"):
    e = json.loads(line)
    print(e["model"], e["time"])
    tests = sorted(((v, r["test"]["sign_p"]) for v, r in e["results"].items()), key=lambda x: x[1])
    holm = {}
    for i, (v, p) in enumerate(tests):
        holm[v] = max(min(1.0, p * (len(tests) - i)), max(holm.values(), default=0))
    for v, r in e["results"].items():
        g = r["setting"]
        print(f"  {v} (λ {g['lam']}, β {g['beta']}, δ {g['delta']}; dev harm {g['harm_rate']:.1%})")
        for part in ("screen", "test", "vctk"):
            x = r[part]
            lo, hi = x["diff_everyday_ci"]
            print(f"    {part:6} {x['base_everyday_wer']:.2%} -> {x['new_everyday_wer']:.2%} ({x['rel_change']:+.1%}), "
                  f"CI of difference {lo * 100:+.2f} to {hi * 100:+.2f} points, better/worse {x['better']}/{x['worse']}, "
                  f"sign p {x['sign_p']:.2g}, harm {x['harm_rate']:.2%} ({x['harmed']}), fixed {x['fixed']}")
        t, vc = r["test"], r["vctk"]
        go = t["rel_change"] <= REL and t["diff_everyday_ci"][1] < 0 and t["harm_rate"] <= HARM_LIMIT and vc["diff_everyday_ci"][0] <= 0
        print(f"    Holm-adjusted test p {holm[v]:.2g}; decision: {'go' if go else 'no-go'}"
              f" (needs ≤ −5% with CI below 0, harm ≤ 0.5%, VCTK not worse)")
for part in ("screen", "test", "vctk"):
    s = json.load(open(WORK / f"harm-suggest-SmolLM2-135M-Instruct-Q8_0.gguf-{part}.json"))["summary"]
    fl, fh = s["fix_diff_ci"]
    hl, hh = s["harm_diff_ci"]
    print(f"S {part}: {s['marks']} Tight marks ({s['multi_alternative_marks']} with more than one alternative); "
          f"one-tap fix {s['fix_shipped']:.1%} shipped, {s['fix_model']:.1%} model (CI {fl * 100:+.1f} to {fh * 100:+.1f} points); "
          f"one-tap harm {s['harm_shipped']:.1%} shipped, {s['harm_model']:.1%} model (CI {hl * 100:+.1f} to {hh * 100:+.1f}); "
          f"model better/worse {s['better']}/{s['worse']}, sign p {s['sign_p']:.2g}")
