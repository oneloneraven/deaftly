"""Spike #448: score sentences in one batched pass through libllama (ctypes), instead of one HTTP request per token.

Validated against lm.Server's teacher forcing (itself checked against the free distribution) by fastlm.py check.
"""
import ctypes as C
import os

import numpy as np

from common import ROOT, WORK

LIB = ROOT / "tools/llm-spike/llama-b12969"
MODELS = WORK / "models"

os.environ.setdefault("GGML_BACKEND_DIR", str(LIB))
_ggml = C.CDLL(str(LIB / "libggml.so.1"), mode=C.RTLD_GLOBAL)
_ggml.ggml_backend_load_all_from_path.restype = None
_ggml.ggml_backend_load_all_from_path.argtypes = [C.c_char_p]
_ggml.ggml_backend_load_all_from_path(str(LIB).encode())
_lib = C.CDLL(str(LIB / "libllama.so"), mode=C.RTLD_GLOBAL)


class Params(C.Structure):
    # Opaque and oversized: filled by the library's default-params functions and passed back unchanged except where set
    # by offset. Passed last in every call, so the extra bytes are never read.
    _fields_ = [("raw", C.c_uint8 * 1024)]


class Batch(C.Structure):
    _fields_ = [("n_tokens", C.c_int32), ("token", C.POINTER(C.c_int32)), ("embd", C.POINTER(C.c_float)),
                ("pos", C.POINTER(C.c_int32)), ("n_seq_id", C.POINTER(C.c_int32)),
                ("seq_id", C.POINTER(C.POINTER(C.c_int32))), ("logits", C.POINTER(C.c_int8))]


_lib.llama_backend_init.restype = None
_lib.llama_model_default_params.restype = Params
_lib.llama_context_default_params.restype = Params
_lib.llama_model_load_from_file.restype = C.c_void_p
_lib.llama_model_load_from_file.argtypes = [C.c_char_p, Params]
_lib.llama_init_from_model.restype = C.c_void_p
_lib.llama_init_from_model.argtypes = [C.c_void_p, Params]
_lib.llama_model_get_vocab.restype = C.c_void_p
_lib.llama_model_get_vocab.argtypes = [C.c_void_p]
_lib.llama_vocab_n_tokens.restype = C.c_int32
_lib.llama_vocab_n_tokens.argtypes = [C.c_void_p]
_lib.llama_tokenize.restype = C.c_int32
_lib.llama_tokenize.argtypes = [C.c_void_p, C.c_char_p, C.c_int32, C.POINTER(C.c_int32), C.c_int32, C.c_bool, C.c_bool]
_lib.llama_decode.restype = C.c_int32
_lib.llama_decode.argtypes = [C.c_void_p, Batch]
_lib.llama_get_logits_ith.restype = C.POINTER(C.c_float)
_lib.llama_get_logits_ith.argtypes = [C.c_void_p, C.c_int32]
_lib.llama_get_logits.restype = C.POINTER(C.c_float)
_lib.llama_get_logits.argtypes = [C.c_void_p]
_lib.llama_get_memory.restype = C.c_void_p
_lib.llama_get_memory.argtypes = [C.c_void_p]
_lib.llama_memory_clear.restype = None
_lib.llama_memory_clear.argtypes = [C.c_void_p, C.c_bool]
_lib.llama_free.argtypes = [C.c_void_p]
_lib.llama_model_free.argtypes = [C.c_void_p]
_lib.llama_backend_init()

# llama_context_params offsets (llama.h at b12969): n_ctx 0, n_batch 4, n_ubatch 8, ..., n_threads 28, n_threads_batch 32,
# then enums ctx_type 36, rope_scaling_type 40, pooling_type 44, attention_type 48, flash_attn_type 52.
OFF_N_CTX, OFF_N_BATCH, OFF_N_UBATCH, OFF_THREADS, OFF_THREADS_BATCH, OFF_FLASH = 0, 4, 8, 28, 32, 52


def _set_i32(params, offset, value):
    C.c_int32.from_buffer(params.raw, offset).value = value


class Model:
    def __init__(self, model, threads=4, n_ctx=512):
        mp = _lib.llama_model_default_params()
        self.model = _lib.llama_model_load_from_file(str(MODELS / model).encode(), mp)
        if not self.model:
            raise RuntimeError(f"could not load {model}")
        cp = _lib.llama_context_default_params()
        for off, v in ((OFF_N_CTX, n_ctx), (OFF_N_BATCH, n_ctx), (OFF_N_UBATCH, n_ctx), (OFF_THREADS, threads),
                       (OFF_THREADS_BATCH, threads), (OFF_FLASH, 0)):
            _set_i32(cp, off, v)
        self.ctx = _lib.llama_init_from_model(self.model, cp)
        if not self.ctx:
            raise RuntimeError("could not create a context")
        self.vocab = _lib.llama_model_get_vocab(self.model)
        self.n_vocab = _lib.llama_vocab_n_tokens(self.vocab)
        self.n_ctx = n_ctx

    def close(self):
        _lib.llama_free(self.ctx)
        _lib.llama_model_free(self.model)

    def __enter__(self):
        return self

    def __exit__(self, *a):
        self.close()

    def tokenize(self, text, special=False):
        b = text.encode()
        buf = (C.c_int32 * (len(b) + 16))()
        n = _lib.llama_tokenize(self.vocab, b, len(b), buf, len(buf), special, False)
        if n < 0:
            raise ValueError("tokenize failed")
        return list(buf[:n])

    def logprobs(self, tokens, first):
        """Log probability of tokens[i] given tokens[:i], for i >= first."""
        n = len(tokens)
        if n > self.n_ctx:
            raise ValueError("too long")
        _lib.llama_memory_clear(_lib.llama_get_memory(self.ctx), True)
        tok = (C.c_int32 * n)(*tokens)
        pos = (C.c_int32 * n)(*range(n))
        nseq = (C.c_int32 * n)(*([1] * n))
        seq0 = (C.c_int32 * 1)(0)
        seqs = (C.POINTER(C.c_int32) * n)(*([C.cast(seq0, C.POINTER(C.c_int32))] * n))
        want = (C.c_int8 * n)(*[1 if i >= first - 1 else 0 for i in range(n)])
        batch = Batch(n, tok, None, pos, nseq, seqs, want)
        rc = _lib.llama_decode(self.ctx, batch)
        if rc != 0:
            raise RuntimeError(f"decode failed: {rc}")
        rows = [i - 1 for i in range(max(first, 1), n)]
        if not rows:
            return []
        # Outputs are stored contiguously in batch order, so row 0 of llama_get_logits is position first-1.
        base = np.ctypeslib.as_array(_lib.llama_get_logits(self.ctx), shape=(len(rows), self.n_vocab))
        logits = base.astype(np.float64)
        m = logits.max(axis=1, keepdims=True)
        lse = (m + np.log(np.exp(logits - m).sum(axis=1, keepdims=True)))[:, 0]
        picked = logits[np.arange(len(rows)), [tokens[i + 1] for i in rows]]
        return [float(x) for x in picked - lse]

    def score(self, prefix, text):
        pre = self.tokenize(prefix, special=True)
        toks = self.tokenize(text)
        lps = self.logprobs(pre + toks, len(pre))
        return sum(lps), lps


def check(model, sentences):
    """Compare with the HTTP teacher-forcing scorer on the same sentences."""
    from lm import Server

    with Model(model) as fast:
        a = [fast.score(p, t)[0] for p, t in sentences]
    with Server(model) as slow:
        b = [slow.score(p, t)[0] for p, t in sentences]
    diffs = [abs(x - y) for x, y in zip(a, b)]
    return {"model": model, "n": len(sentences), "max_abs_diff": max(diffs), "mean_abs_diff": sum(diffs) / len(diffs)}


if __name__ == "__main__":
    import json
    import sys

    sents = [("\n", "Can I book a table for two at eight please"), ("\n", "It's about my council tax bill"),
             ("\nSee you later\n", "I need a return ticket to Loughborough"), ("\n", "Kind of book a table for two at eight"),
             ("\n", "Do you take contactless or only cash"), ("\n", "We're meeting Alia and Marcus in Peckham")]
    for m in sys.argv[1:]:
        print(json.dumps(check(m, sents)), flush=True)
