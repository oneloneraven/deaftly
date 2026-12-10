"""Spike #448: paired, speaker-clustered comparisons for the historical phone results of #287 (OnePlus 13), scored with
the #287 normaliser (tools/stt-spike/analyse.py), so the earlier point estimates get intervals."""
import json
import sys
from collections import defaultdict

import jiwer

sys.path.insert(0, "../stt-spike")
from common import cluster_bootstrap, sign_test  # noqa: E402

SP = "../../docs/spikes/287-speech-to-text-models/raw/"
ns = {}
exec(open("../stt-spike/analyse.py").read().split("manifest =")[0], ns)
norm = ns["norm"]
manifest = {c["id"]: c for c in json.load(open("../stt-spike/clips/manifest.json"))}


def rows(name):
    return {(r["cond"], r["id"]): r for r in json.load(open(SP + name))["rows"]}


def errors(ref, hyp):
    out = jiwer.process_words(ref, hyp or "<empty>")
    return out.substitutions + out.deletions + out.insertions


if __name__ == "__main__":
    a, b = rows("phone-sherpa-librigiga-70M.json"), rows("phone-android-en-GB.json")
    for cond in ("clean", "pcafeter-5db"):
        keys = sorted(k for k in a if k[0] == cond and k in b)
        per = []
        for k in keys:
            ref = norm(manifest[k[1]]["text"])
            per.append({"spk": manifest[k[1]]["speaker"], "a": errors(ref, norm(a[k]["hyp"])),
                        "b": errors(ref, norm(b[k]["hyp"])), "n": len(ref.split())})
        n = sum(p["n"] for p in per)
        ea, eb = sum(p["a"] for p in per), sum(p["b"] for p in per)
        ci = cluster_bootstrap(per, [p["spk"] for p in per],
                               lambda s: (sum(x["a"] for x in s) - sum(x["b"] for x in s)) / sum(x["n"] for x in s))
        better, worse = sum(p["a"] < p["b"] for p in per), sum(p["a"] > p["b"] for p in per)
        print(f"{cond}: clips {len(keys)}, words {n}, libri-giga errors {ea} ({ea / n:.2%}), Google en-GB errors {eb} "
              f"({eb / n:.2%}); difference {(ea - eb) / n:+.2%}, 95% speaker-clustered CI [{ci[0]:+.2%}, {ci[1]:+.2%}]; "
              f"clips better {better}, worse {worse}, sign test p={sign_test(better, worse):.3f}")
