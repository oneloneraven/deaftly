"""Spike #448: controls for the approach A final pass. Beam scores alone (lambda=0, beta=0) against the shown text,
each finalist against beam-only and against the trigram, per part, with Holm-adjusted sign-test p-values."""
import json

from common import WORK, cluster_bootstrap, sign_test, summary
from dataset import load
from rescore import cache_path, compare, evaluate, rows_for

FINAL = {"SmolLM2-135M.Q8_0.gguf": (0.5, 0), "SmolLM2-135M-Instruct-Q8_0.gguf": (0.5, 0), "trigram": (0.3, 0)}


def head_to_head(rows, a, b):
    err = lambda c: c["sub"] + c["del"] + c["ins"]
    pairs = list(zip(a, b))
    better = sum(1 for x, y in pairs if err(y) < err(x))
    worse = sum(1 for x, y in pairs if err(y) > err(x))
    ci = cluster_bootstrap(pairs, [r["cluster"] for r in rows],
                           lambda s: summary([p[1] for p in s])["everyday_wer"] - summary([p[0] for p in s])["everyday_wer"])
    return {"a": summary(a)["everyday_wer"], "b": summary(b)["everyday_wer"], "diff_ci": ci, "better": better,
            "worse": worse, "p": sign_test(better, worse)}


def holm(ps):
    order = sorted(range(len(ps)), key=lambda i: ps[i])
    out, running = [0.0] * len(ps), 0.0
    for rank, i in enumerate(order):
        running = max(running, min(1.0, (len(ps) - rank) * ps[i]))
        out[i] = running
    return out


if __name__ == "__main__":
    rows = load()
    parts = {"screen": rows_for("screen"), "test": [r for r in rows if r["part"] == "test"],
             "vctk": [r for r in rows if r["part"] == "vctk"]}
    report, tests = {}, []
    for part, rs in parts.items():
        cache_any = json.load(open(cache_path("trigram", True)))
        shown, beam = evaluate(rs, cache_any, True, 0, 0)
        report[(part, "beam-only vs shown")] = compare(rs, shown, beam)
        news = {}
        for m, (lam, beta) in FINAL.items():
            news[m] = evaluate(rs, json.load(open(cache_path(m, True))), True, lam, beta)[1]
            report[(part, f"{m} vs shown")] = compare(rs, shown, news[m])
            report[(part, f"{m} vs beam-only")] = head_to_head(rs, beam, news[m])
        for m in ("SmolLM2-135M.Q8_0.gguf", "SmolLM2-135M-Instruct-Q8_0.gguf"):
            report[(part, f"{m} vs trigram")] = head_to_head(rs, news["trigram"], news[m])
    keys = [k for k in report if k[0] in ("test", "vctk") and k[1].endswith("vs shown")]
    adj = holm([report[k]["sign_p"] for k in keys])
    for k, a in zip(keys, adj):
        report[k]["sign_p_holm"] = a
    with open(WORK / "final-controls.json", "w") as fh:
        json.dump({f"{p} | {n}": v for (p, n), v in report.items()}, fh, indent=1)
    for (p, n), v in report.items():
        if "a" in v:
            print(f"{p:6} {n:45} {v['a']:.4f} -> {v['b']:.4f} ci=[{v['diff_ci'][0]:+.4f},{v['diff_ci'][1]:+.4f}] "
                  f"b/w={v['better']}/{v['worse']} p={v['p']:.2g}")
        else:
            print(f"{p:6} {n:45} {v['base_everyday_wer']:.4f} -> {v['new_everyday_wer']:.4f} rel={v['rel_change']:+.4f} "
                  f"ci=[{v['diff_everyday_ci'][0]:+.4f},{v['diff_everyday_ci'][1]:+.4f}] b/w={v['better']}/{v['worse']} "
                  f"harm={v['harm_rate']:.4f} fixed={v['fixed']} p={v['sign_p']:.2g} holm={v.get('sign_p_holm', float('nan')):.2g}")
