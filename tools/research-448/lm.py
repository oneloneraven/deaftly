"""Spike #448: llama.cpp server client. Sentence scoring by grammar-forced decoding, and constrained generation.

Forcing a literal grammar returns the model's raw log probability of each forced token (checked in selfcheck()).
"""
import json
import subprocess
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor

from common import ROOT, WORK

SERVER = ROOT / "tools/llm-spike/llama-b12969/llama-server"
MODELS = WORK / "models"


def literal(text):
    return '"' + text.replace("\\", "\\\\").replace('"', '\\"') + '"'


class Server:
    def __init__(self, model, port=8940, slots=4, threads=8, ctx=2048):
        self.port = port
        self.model = model
        self.proc = subprocess.Popen(
            [str(SERVER), "-m", str(MODELS / model), "--port", str(port), "-t", str(threads), "-np", str(slots),
             "-c", str(ctx * slots), "--no-webui", "--seed", "448", "-fa", "off"],
            stdout=subprocess.DEVNULL, stderr=open(WORK / f"server-{port}.log", "w"))
        for _ in range(240):
            try:
                urllib.request.urlopen(f"http://127.0.0.1:{port}/health", timeout=2)
                break
            except Exception:
                time.sleep(0.5)
        else:
            self.proc.terminate()
            raise RuntimeError("server did not start")
        self.pool = ThreadPoolExecutor(slots)
        self.memo = {}

    def close(self):
        self.pool.shutdown()
        self.proc.terminate()
        self.proc.wait()

    def __enter__(self):
        return self

    def __exit__(self, *a):
        self.close()

    def post(self, path, body):
        req = urllib.request.Request(f"http://127.0.0.1:{self.port}{path}", json.dumps(body).encode(), {"Content-Type": "application/json"})
        return json.load(urllib.request.urlopen(req, timeout=600))

    def ids(self, text, special=False):
        return self.post("/tokenize", {"content": text, "add_special": special})["tokens"]

    def canonical(self, text):
        """The tokenizer's own pieces for text, without special tokens."""
        out = self.post("/tokenize", {"content": text, "add_special": False, "with_pieces": True})
        return [t["piece"] for t in out["tokens"]]

    def token_logprob(self, prompt, token):
        """Raw log probability of token after the prompt ids, by teacher forcing (a +100 bias makes it the one generated;
        the reported probability is taken before sampling, so the bias doesn't change it)."""
        key = (tuple(prompt), token)
        if key not in self.memo:
            out = self.post("/completion", {
                "prompt": list(prompt), "n_predict": 1, "n_probs": 1, "temperature": 0, "post_sampling_probs": False,
                "logit_bias": [[token, 100]], "cache_prompt": True})
            p = out["completion_probabilities"][0]
            if p["id"] != token:
                raise ValueError(f"forcing failed: got {p['id']} wanted {token}")
            self.memo[key] = p["logprob"]
        return self.memo[key]

    def score(self, prefix, text):
        """Log probability of text after prefix, over the canonical tokens of text, as (total, [logprob per token])."""
        pre = self.ids(prefix, special=True)
        toks = self.ids(text)
        lps = [self.token_logprob(pre + toks[:i], toks[i]) for i in range(len(toks))]
        return sum(lps), lps

    def score_many(self, items):
        """items: (prefix, text) pairs. Returns totals in order."""
        return list(self.pool.map(lambda it: self.score(*it)[0], items))

    def generate(self, prompt, grammar=None, n_predict=64, stop=("\n",)):
        body = {"prompt": prompt, "n_predict": n_predict, "temperature": 0, "stop": list(stop), "cache_prompt": True}
        if grammar:
            body["grammar"] = grammar
        out = self.post("/completion", body)
        return out["content"], out.get("timings", {})

    def generate_many(self, prompts, grammar=None, n_predict=64, stop=("\n",)):
        return list(self.pool.map(lambda p: self.generate(p, grammar, n_predict, stop), prompts))

    def template(self, messages):
        """The model's own chat template, applied by the server, with the assistant turn opened."""
        return self.post("/apply-template", {"messages": messages, "add_generation_prompt": True})["prompt"]


def selfcheck(model):
    """Teacher-forced log probabilities must equal the free distribution's, token by token, over a multi-token sentence."""
    with Server(model) as s:
        prefix, text = "\n", "Can I book a table for two at eight please"
        pre, toks = s.ids(prefix, special=True), s.ids(text)
        worst = 0.0
        for i, t in enumerate(toks):
            free = s.post("/completion", {"prompt": pre + toks[:i], "n_predict": 1, "n_probs": 50, "temperature": 0,
                                          "post_sampling_probs": False})
            top = {x["id"]: x["logprob"] for x in free["completion_probabilities"][0]["top_logprobs"]}
            if t in top:
                worst = max(worst, abs(top[t] - s.token_logprob(pre + toks[:i], t)))
        total, lps = s.score(prefix, text)
        return {"model": model, "tokens": s.canonical(text), "total": round(total, 3), "max_abs_diff_in_top50": worst,
                "match": worst < 1e-3}


if __name__ == "__main__":
    import sys

    for m in sys.argv[1:]:
        try:
            print(json.dumps(selfcheck(m)), flush=True)
        except Exception as e:
            print(json.dumps({"model": m, "error": str(e)}), flush=True)
