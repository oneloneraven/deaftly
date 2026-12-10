"""Spike #448, approaches C and D: instruction models choosing between, or rewriting, the recogniser's hypotheses.

C (choice): the model sees the shown text and the distinct alternatives as numbered options; a grammar allows only an
  option number, so it can't produce anything else.
D (rewrite): the model writes the corrected sentence; generation stops at the first newline or at 1.5 times the
  shown text's length in tokens plus 16.
  An optional guard keeps the shown text if the rewrite changes more than G words (exploratory).

Every prompt is built here from committed text; examples come from EdAcc dev clips outside the tuning subsample.

Usage:
  correct.py run MODEL VARIANT ROWS     ROWS: tune (400 dev clips) | final (test + VCTK). Writes work/correct/<...>.jsonl
  correct.py score MODEL VARIANT ROWS [--guard=G]
Variants: c0, c3 (choice, 0 or 3 examples), d0, d3, d8 (rewrite with 0, 3 or 8 examples), and the same with -ctx
  (the previous message of the conversation is given as context).
"""
import json
import sys
import time

from common import WORK, cluster_bootstrap, counts, sign_test, summary, words
from dataset import load, shown
from rescore import cased, subsample

OUT = WORK / "correct"

SYSTEM_C = (
    "You help a deaf person read what a hearing person said. A speech recogniser heard one short spoken message in an "
    "everyday conversation and wrote several guesses. Pick the guess that is most likely what the person actually said: "
    "the one that makes the most sense as natural spoken English. Answer with the number of the guess only."
)
SYSTEM_D = (
    "You help a deaf person read what a hearing person said. A speech recogniser heard one short spoken message in an "
    "everyday conversation. You get its best guess and its other guesses. Write the message the person most likely said. "
    "Fix a word only if it is clearly wrong and the right word is obvious from the guesses or the sentence. Otherwise "
    "copy the best guess exactly. Write one line with the message only."
)


def options(msg):
    seen, out = set(), []
    for t in [msg["text"].lower()] + [h["text"] for h in msg["hypotheses"]]:
        t = " ".join(t.split())
        if t and t not in seen:
            seen.add(t)
            out.append(t)
    return out[:5]


def user_c(msg, context):
    lines = ([f"Previous message: {cased(context)}"] if context else []) + ["Guesses:"]
    lines += [f"{i + 1}. {cased(t)}" for i, t in enumerate(options(msg))]
    return "\n".join(lines)


def user_d(msg, context):
    opts = options(msg)
    lines = ([f"Previous message: {cased(context)}"] if context else []) + [f"Best guess: {cased(opts[0])}"]
    lines += [f"Other guess: {cased(t)}" for t in opts[1:]]
    return "\n".join(lines)


def example_pool(rows, tuning):
    """Clips of the 1,000-clip dev subsample outside the 400 used for tuning, with one message, in a fixed shuffled
    order. Drawn from a fixed set so the examples are the same whenever the prompts are built."""
    import random

    skip = {r["clip"] for r in tuning}
    pool = sorted((r for r in subsample(rows, 1000) if r["clip"] not in skip and len(r["messages"]) == 1
                   and len(words(r["ref"])) >= 4), key=lambda r: r["clip"])
    random.Random(448).shuffle(pool)
    return pool


def examples(rows, tuning, kind, n):
    """Half where the shown text is wrong and the reference is one of the options, half where the shown text is right."""
    pool = example_pool(rows, tuning)
    fix = [r for r in pool if words(r["ref"]) != words(r["messages"][0]["text"])
           and any(words(o) == words(r["ref"]) for o in options(r["messages"][0]))]
    keep = [r for r in pool if words(r["ref"]) == words(r["messages"][0]["text"]) and len(options(r["messages"][0])) > 1]
    chosen = []
    for i in range(n):
        src = fix if i % 2 == 0 else keep
        chosen.append(src[i // 2])
    out = []
    for r in chosen:
        m = r["messages"][0]
        opts = options(m)
        if kind == "c":
            ans = str(next(i + 1 for i, o in enumerate(opts) if words(o) == words(r["ref"])))
            out.append((user_c(m, ""), ans))
        else:
            ans = cased(next(o for o in opts if words(o) == words(r["ref"])))
            out.append((user_d(m, ""), ans))
    return out


def parse(variant):
    kind = variant[0]
    n = int(variant[1])
    return kind, n, variant.endswith("-ctx")


def build(server, kind, shots, msg, context):
    messages = [{"role": "system", "content": SYSTEM_C if kind == "c" else SYSTEM_D}]
    for u, a in shots:
        messages += [{"role": "user", "content": u}, {"role": "assistant", "content": a}]
    messages.append({"role": "user", "content": (user_c if kind == "c" else user_d)(msg, context)})
    return server.template(messages)


def rows_for(which):
    rows = load()
    tuning = subsample([r for r in rows if r["part"] == "dev"], 400)
    if which == "tune":
        return rows, tuning, tuning
    if which == "final":
        return rows, tuning, [r for r in rows if r["part"] in ("test", "vctk")]
    raise ValueError(which)


def path(model, variant, which):
    return OUT / f"{which}-{variant}-{model}.jsonl"


def run(model, variant, which):
    from lm import Server

    kind, n, ctx = parse(variant)
    rows, tuning, target = rows_for(which)
    shots = examples(rows, tuning, kind, n)
    OUT.mkdir(exist_ok=True)
    out = path(model, variant, which)
    done = {json.loads(l)["clip"] for l in open(out)} if out.exists() else set()
    todo = [r for r in target if r["clip"] not in done]
    print(f"{model} {variant} {which}: {len(todo)} clips", flush=True)
    t0 = time.time()
    with Server(model, slots=4, threads=6, ctx=4096) as s:
        def one(r):
            texts, secs, raws = [], [], []
            for m in r["messages"]:
                opts = options(m)
                if len(opts) < 2 and kind == "c":
                    texts.append(m["text"])
                    raws.append(None)
                    secs.append(0.0)
                    continue
                prompt = build(s, kind, shots, m, r["context"] if ctx else "")
                if kind == "c":
                    grammar = "root ::= [1-" + str(len(opts)) + "]"
                    raw, timing = s.generate(prompt, grammar=grammar, n_predict=2, stop=())
                    pick = int(raw.strip()) - 1 if raw.strip().isdigit() and 0 < int(raw.strip()) <= len(opts) else 0
                    texts.append(opts[pick])
                else:
                    # Room for the message plus half again, so long messages are never cut off by the cap.
                    cap = len(s.ids(m["text"])) * 3 // 2 + 16
                    raw, timing = s.generate(prompt, n_predict=cap, stop=("\n",))
                    texts.append(raw.strip() or m["text"])
                raws.append(raw)
                secs.append((timing.get("prompt_ms", 0) + timing.get("predicted_ms", 0)) / 1000)
            return {"clip": r["clip"], "texts": texts, "raw": raws, "secs": secs}

        with open(out, "a") as fh:
            for i, res in enumerate(s.pool.map(one, todo)):
                fh.write(json.dumps(res) + "\n")
                if (i + 1) % 200 == 0:
                    print(f"  {i + 1}/{len(todo)} {time.time() - t0:.0f}s", flush=True)
    print(f"  done {time.time() - t0:.0f}s", flush=True)


def changed_words(a, b):
    import jiwer

    a, b = words(a), words(b)
    if not a or not b:
        return max(len(a), len(b))
    o = jiwer.process_words(" ".join(a), " ".join(b))
    return o.substitutions + o.deletions + o.insertions


LABEL = __import__("re").compile(r"^\s*(best guess|other guess|guess|message|answer|corrected( message)?)\s*[:\-]\s*", __import__("re").I)


def clean(text):
    """Strip a leading prompt label the model echoed ("Other guess: ..."), which is formatting, not a correction."""
    return LABEL.sub("", text).strip().strip('"').strip()


def evaluate(model, variant, which, guard=None, cleaned=False):
    rows, _, target = rows_for(which)
    got = {}
    for line in open(path(model, variant, which)):
        d = json.loads(line)
        got[d["clip"]] = d
    results = {}
    parts = ("tune",) if which == "tune" else ("test", "vctk")
    leaks = 0
    for part in parts:
        rs = [r for r in target if (which == "tune" or r["part"] == part) and r["clip"] in got]
        base, new = [], []
        for r in rs:
            texts = got[r["clip"]]["texts"]
            final = []
            for m, t in zip(r["messages"], texts):
                if any(tag in t.lower() for tag in ("guess", "message", "<|", "assistant", "user:")):
                    leaks += 1
                if cleaned:
                    t = clean(t) or m["text"]
                if guard is not None and changed_words(m["text"], t) > guard:
                    t = m["text"]
                final.append(t)
            ref = words(r["ref"])
            base.append(counts(ref, words(shown(r))))
            new.append(counts(ref, words(" ".join(final))))
        pairs = list(zip(base, new))
        err = lambda c: c["sub"] + c["del"] + c["ins"]
        better = sum(1 for b, n in pairs if err(n) < err(b))
        worse = sum(1 for b, n in pairs if err(n) > err(b))
        sb, sn = summary(base), summary(new)
        diff = cluster_bootstrap(pairs, [r["cluster"] for r in rs],
                                 lambda s_: summary([x[1] for x in s_])["everyday_wer"] - summary([x[0] for x in s_])["everyday_wer"],
                                 n=2000 if which == "tune" else 10_000)
        secs = sorted(x for r in rs for x in got[r["clip"]]["secs"] if x)
        results[part] = {
            "n": len(rs), "base_everyday_wer": sb["everyday_wer"], "new_everyday_wer": sn["everyday_wer"],
            "rel_change": (sn["everyday_wer"] - sb["everyday_wer"]) / sb["everyday_wer"], "diff_everyday_ci": diff,
            "base_wer": sb["wer"], "new_wer": sn["wer"], "better": better, "worse": worse, "sign_p": sign_test(better, worse),
            "harmed": sum(1 for b, n in pairs if b["exact"] and not n["exact"]),
            "harm_rate": sum(1 for b, n in pairs if b["exact"] and not n["exact"]) / max(len(rs), 1),
            "fixed": sum(1 for b, n in pairs if not b["exact"] and n["exact"]),
            "host_secs_median": secs[len(secs) // 2] if secs else None,
            "host_secs_p95": secs[int(len(secs) * 0.95)] if secs else None,
        }
    entry = {"approach": "C" if variant[0] == "c" else "D", "model": model, "variant": variant, "guard": guard, "cleaned": cleaned,
             "rows": which, "leaks": leaks, "time": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "results": results}
    with open(WORK / ("final-log.jsonl" if which == "final" else "tune-log.jsonl"), "a") as fh:
        fh.write(json.dumps(entry) + "\n")
    return entry


if __name__ == "__main__":
    cmd, model, variant, which = sys.argv[1:5]
    guard = next((int(a.split("=")[1]) for a in sys.argv if a.startswith("--guard=")), None)
    if cmd == "run":
        run(model, variant, which)
    else:
        print(json.dumps(evaluate(model, variant, which, guard, "--clean" in sys.argv), indent=1))
