"""Spike #455: a word trigram with interpolated modified Kneser-Ney smoothing, built from the AMI manual transcripts.

Usage: kn.py build    reads tools/stt-spike/dl/ami/ami_public_manual_1.6.2.zip; writes work/ami-3gram.arpa.gz and prints counts
"""
import collections
import gzip
import html
import math
import re
import sys
import zipfile

from common import WORK

AMI = WORK.parents[1] / "stt-spike/dl/ami/ami_public_manual_1.6.2.zip"
ARPA = WORK / "ami-3gram.arpa.gz"
UNK = -7.0
WORD = re.compile(r"[\w']+")
TAG = re.compile(r'<w [^>]*?(punc="true")?[^>]*?(trunc="true")?[^>]*>([^<]*)</w>')


def sentences():
    """Each speaker's words in order, split into sentences at . ? !, lowercased; truncated words dropped."""
    with zipfile.ZipFile(AMI) as z:
        for name in sorted(n for n in z.namelist() if n.startswith("words/") and n.endswith(".words.xml")):
            current = []
            for line in z.read(name).decode("latin-1").splitlines():
                if "<w " not in line:
                    continue
                text = html.unescape(re.sub(r"<[^>]+>", "", line)).strip()
                if 'punc="true"' in line:
                    if text in (".", "?", "!") and current:
                        yield current
                        current = []
                    continue
                if 'trunc="true"' in line:
                    continue
                current += [w.strip("'") for w in WORD.findall(text.lower()) if w.strip("'")]
            if current:
                yield current


class KneserNey:
    """Interpolated modified Kneser-Ney, orders 1 to 3, log10 probabilities, logp(word, context) like phrases.Ngrams."""

    def __init__(self, sents):
        self.c3 = collections.Counter()
        for s in sents:
            seq = ["<s>", "<s>"] + s + ["</s>"]
            for i in range(2, len(seq)):
                self.c3[tuple(seq[i - 2:i + 1])] += 1
        # Lower orders use continuation counts: how many distinct words precede the n-gram.
        self.c2 = collections.Counter(k[1:] for k in self.c3)
        self.c1 = collections.Counter(k[1:] for k in self.c2)
        self.vocab = {k[0] for k in self.c1}
        self.d = {n: self._discounts(c) for n, c in ((3, self.c3), (2, self.c2), (1, self.c1))}
        self.hist = {n: self._histories(c) for n, c in ((3, self.c3), (2, self.c2), (1, self.c1))}
        self.cache = {}

    @staticmethod
    def _discounts(counts):
        n = collections.Counter(v for v in counts.values() if v <= 4)
        y = n[1] / (n[1] + 2 * n[2]) if n[1] + 2 * n[2] else 0.5
        d = [0.0] + [max(0.0, min(k, k - (k + 1) * y * n[k + 1] / n[k])) if n[k] else 0.5 for k in (1, 2, 3)]
        return d

    @staticmethod
    def _histories(counts):
        h = collections.defaultdict(lambda: [0, 0, 0, 0])
        for k, v in counts.items():
            e = h[k[:-1]]
            e[0] += v
            e[min(v, 3)] += 1
        return h

    def prob(self, word, context):
        key = (word, tuple(context))
        if key in self.cache:
            return self.cache[key]
        n = len(context) + 1
        counts = {3: self.c3, 2: self.c2, 1: self.c1}[n]
        lower = self.prob(word, context[1:]) if n > 1 else 1 / len(self.vocab)
        h = self.hist[n].get(tuple(context))
        if not h or not h[0]:
            p = lower
        else:
            d = self.d[n]
            c = counts.get(tuple(context) + (word,), 0)
            gamma = (d[1] * h[1] + d[2] * h[2] + d[3] * h[3]) / h[0]
            p = max(c - d[min(c, 3)], 0) / h[0] + gamma * lower
        self.cache[key] = p
        return p

    def logp(self, word, context):
        context = list(context)[-2:]
        while len(context) < 2:
            context = ["<s>"] + context
        if word not in self.vocab:
            return UNK
        return math.log10(self.prob(word, context))

    def write_arpa(self, path):
        """Interpolated probabilities for every seen n-gram, with backoff weights, so the model's size can be reported."""
        def backoff(ctx):
            h = self.hist[len(ctx) + 1].get(tuple(ctx))
            if not h or not h[0]:
                return 0.0
            d = self.d[len(ctx) + 1]
            return math.log10((d[1] * h[1] + d[2] * h[2] + d[3] * h[3]) / h[0])
        grams = {1: sorted(self.c1), 2: sorted(self.c2), 3: sorted(self.c3)}
        with gzip.open(path, "wt", encoding="utf-8") as f:
            f.write("\\data\\\n" + "".join(f"ngram {n}={len(g)}\n" for n, g in grams.items()) + "\n")
            for n, g in grams.items():
                f.write(f"\\{n}-grams:\n")
                for k in g:
                    p = math.log10(self.prob(k[-1], list(k[:-1])) if n > 1 else self.prob(k[0], []))
                    line = f"{p:.6f}\t{' '.join(k)}"
                    if n < 3:
                        line += f"\t{backoff(list(k)):.6f}"
                    f.write(line + "\n")
                f.write("\n")
            f.write("\\end\\\n")
        return grams


def load():
    return KneserNey(list(sentences()))


if __name__ == "__main__" and sys.argv[1] == "build":
    sents = list(sentences())
    lm = KneserNey(sents)
    grams = lm.write_arpa(ARPA)
    print(f"sentences {len(sents)}, words {sum(len(s) for s in sents)}, vocabulary {len(lm.vocab)}, "
          f"1-grams {len(grams[1])}, 2-grams {len(grams[2])}, 3-grams {len(grams[3])}, arpa.gz {ARPA.stat().st_size} bytes")
    print("discounts", lm.d)
