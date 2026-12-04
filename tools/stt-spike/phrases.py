"""Spike #398: find rare words that sound like a phrase of common words.

Library used by phrase_eval.py. Pronunciations come from CMUdict, commonness from the app's built SCOWL word list.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CMUDICT = Path(__file__).parent / "dl/cmudict/cmudict.dict"
WORDS = ROOT / "app/build/generated/wordLists/wordlist/british-words.tsv"
SCOWL = ROOT / "app/build/wordListSources/scowl/final"

VOWELS = {"AA", "AE", "AH", "AO", "AW", "AY", "EH", "ER", "EY", "IH", "IY", "OW", "OY", "UH", "UW"}
WEAK = {"AH", "IH", "ER", "UH"}
# Pairs speech often blurs: flapping, voicing at word edges, nasals, dental fricatives.
CHEAP = {frozenset(p) for p in [("T", "D"), ("S", "Z"), ("F", "V"), ("TH", "DH"), ("N", "NG"), ("M", "N"), ("P", "B"), ("K", "G"), ("TH", "T"), ("DH", "D")]}


def load_prons():
    prons = {}
    for line in CMUDICT.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith(";;;"):
            continue
        word, *phones = line.split("#")[0].split()
        word = word.split("(")[0]
        prons.setdefault(word, []).append(tuple(p.rstrip("012") for p in phones))
    return prons


def load_levels():
    levels = {}
    for line in WORDS.read_text(encoding="utf-8").splitlines():
        word, level = line.split("\t")
        levels[word] = int(level)
    return levels


def load_name_only():
    words, names = set(), set()
    for f in SCOWL.iterdir():
        cat, _, rest = f.name.partition("-")
        typ, _, lvl = rest.rpartition(".")
        if cat not in ("english", "british") or not lvl.isdigit() or int(lvl) > 70:
            continue
        got = {w.strip().lower() for w in f.read_text(encoding="latin-1").splitlines() if w.strip()}
        if typ in ("words", "contractions"):
            words |= got
        elif typ in ("upper", "proper-names"):
            names |= got
    return names - words


def sub_cost(a, b):
    if a == b:
        return 0.0
    if frozenset((a, b)) in CHEAP:
        return 0.3
    if a in VOWELS and b in VOWELS:
        return 0.4 if (a in WEAK or b in WEAK) else 0.7
    return 1.0


def indel_cost(p):
    return 0.5 if p in WEAK or p in ("HH", "T", "D") else 1.0


def distance(a, b):
    row = [0.0]
    for p in b:
        row.append(row[-1] + indel_cost(p))
    for x in a:
        nxt = [row[0] + indel_cost(x)]
        for j, y in enumerate(b, 1):
            nxt.append(min(row[j - 1] + sub_cost(x, y), row[j] + indel_cost(x), nxt[j - 1] + indel_cost(y)))
        row = nxt
    return row[-1]


class Trie:
    def __init__(self):
        self.kids = {}
        self.words = []


def build_trie(prons, vocab):
    root = Trie()
    for word in vocab:
        for pron in prons.get(word, []):
            node = root
            for p in pron:
                node = node.kids.setdefault(p, Trie())
            node.words.append(word)
    return root


class Matcher:
    """Finds sequences of up to max_words common words whose joined phonemes are within budget of a target."""

    def __init__(self, prons, levels, common_level, max_words=3):
        self.prons = prons
        self.levels = levels
        vocab = [w for w, l in levels.items() if l <= common_level and w in prons]
        self.trie = build_trie(prons, vocab)
        self.max_words = max_words

    def phrases(self, target, budget):
        found = {}
        n = len(target)
        first = [0.0] * (n + 1)
        for j in range(1, n + 1):
            first[j] = first[j - 1] + indel_cost(target[j - 1])

        def walk(node, row, words, used):
            for p, kid in node.kids.items():
                nxt = [row[0] + indel_cost(p)]
                for j in range(1, n + 1):
                    nxt.append(min(row[j - 1] + sub_cost(p, target[j - 1]), row[j] + indel_cost(p), nxt[j - 1] + indel_cost(target[j - 1])))
                if min(nxt) > budget:
                    continue
                for w in kid.words:
                    phrase = words + (w,)
                    if nxt[n] <= budget and len(phrase) > 1:
                        cost = nxt[n]
                        if found.get(phrase, budget + 1) > cost:
                            found[phrase] = cost
                    if used + 1 < self.max_words:
                        walk(self.trie, nxt, phrase, used + 1)
                walk(kid, nxt, words, used)

        walk(self.trie, first, (), 0)
        return found



LM = Path(__file__).parent / "dl/librispeech-lm/3-gram.pruned.1e-7.arpa.gz"


class Ngrams:
    """A backoff trigram model read from ARPA, lowercased, log10 probabilities."""

    def __init__(self, path=LM):
        import gzip

        self.prob, self.back = {}, {}
        order = 0
        with gzip.open(path, "rt", encoding="utf-8") as f:
            for line in f:
                line = line.rstrip("\n")
                if line.startswith("\\") and line.endswith("-grams:"):
                    order = int(line[1])
                    continue
                if not order or not line or line.startswith("\\"):
                    continue
                parts = line.split("\t")
                key = tuple(parts[1].lower().split())
                self.prob[key] = float(parts[0])
                if len(parts) > 2:
                    self.back[key] = float(parts[2])
        self.unk = self.prob.get(("<unk>",), -7.0)

    def logp(self, word, context):
        for n in range(len(context), -1, -1):
            key = tuple(context[len(context) - n:]) + (word,)
            if key in self.prob:
                return self.prob[key] + sum(self.back.get(tuple(context[len(context) - m:]), 0.0) for m in range(n + 1, len(context) + 1))
        return self.unk + sum(self.back.get(tuple(context[len(context) - m:]), 0.0) for m in range(1, len(context) + 1))

    def sentence(self, words):
        ctx, total = ["<s>"], 0.0
        for w in list(words) + ["</s>"]:
            total += self.logp(w, ctx[-2:])
            ctx.append(w)
        return total
