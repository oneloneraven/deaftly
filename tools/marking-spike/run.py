import json, re, subprocess, sys, time, urllib.request
from pathlib import Path

import jiwer

HERE = Path(__file__).parent
SERVER = HERE / "llama.cpp" / "llama-server"
PORT = 8931

SYSTEM = (
    "You correct speech recognition errors. A hearing person in the UK spoke a short message to a deaf person, "
    "and an on-device recogniser transcribed it. You get the recogniser's best guess and its other guesses. "
    "Write the sentence the speaker most likely said. Fix misheard words, names, places and phrases using your "
    "knowledge of everyday British English. Change only words that are clearly wrong and keep every other word "
    "exactly as it is. Reply with the corrected sentence only, in lower case, with no explanation."
)


def norm(t):
    t = re.sub(r"<think>.*?</think>", "", t, flags=re.S).lower().replace("’", "'")
    t = re.sub(r"[^a-z0-9' ]+", " ", t)
    return re.sub(r"^(best|other) guess ", "", " ".join(t.split()))


def prompt(case):
    lines = [f"Best guess: {case['best']}"] + [f"Other guess: {a}" for a in case["alts"]]
    return "\n".join(lines)


def ask(text, no_think):
    body = {
        "messages": [{"role": "system", "content": SYSTEM}, {"role": "user", "content": text + (" /no_think" if no_think else "")}],
        "temperature": 0,
        "max_tokens": 64,
    }
    req = urllib.request.Request(f"http://127.0.0.1:{PORT}/v1/chat/completions", json.dumps(body).encode(), {"Content-Type": "application/json"})
    t0 = time.perf_counter()
    out = json.load(urllib.request.urlopen(req, timeout=300))
    return out["choices"][0]["message"]["content"], time.perf_counter() - t0, out.get("usage", {})


def errors(ref, hyp):
    return jiwer.process_words(ref, hyp or "x").wer * len(ref.split())


def main(model):
    cases = json.load(open(HERE / "cases.json"))
    proc = subprocess.Popen([str(SERVER), "-m", str(HERE / "models" / model), "--port", str(PORT), "-t", "4", "-c", "2048", "--no-webui"],
                            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        for _ in range(120):
            try:
                urllib.request.urlopen(f"http://127.0.0.1:{PORT}/health", timeout=2)
                break
            except Exception:
                time.sleep(1)
        rows = []
        for c in cases:
            raw, secs, usage = ask(prompt(c), "qwen3" in model.lower())
            out = norm(raw)
            rows.append({**c, "out": out, "secs": round(secs, 2), "usage": usage,
                         "err_in": errors(c["ref"], norm(c["best"])), "err_out": errors(c["ref"], out)})
    finally:
        proc.terminate()
        proc.wait()
    Path(HERE / "results").mkdir(exist_ok=True)
    json.dump(rows, open(HERE / "results" / f"{model}.json", "w"), indent=1)
    ein = sum(r["err_in"] for r in rows)
    eout = sum(r["err_out"] for r in rows)
    broke = sum(1 for r in rows if r["err_out"] > r["err_in"])
    print(f"{model}: word errors {ein:.0f} -> {eout:.0f}, sentences made worse {broke}, median {sorted(r['secs'] for r in rows)[len(rows)//2]} s")
    for r in rows:
        mark = "FIXED" if r["err_out"] < r["err_in"] else ("WORSE" if r["err_out"] > r["err_in"] else "same")
        print(f"  {mark:5} {r['best']}  ->  {r['out']}")


if __name__ == "__main__":
    main(sys.argv[1])
