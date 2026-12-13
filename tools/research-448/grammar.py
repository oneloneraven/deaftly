"""Spike #466: rule-based grammar checks on shown text (docs/spikes/466-grammar-check/plan.md).

Each rule returns marks as (start, end, fix or None, rule) in character offsets of the text it was given.
"""
import json
import re
import subprocess
from functools import lru_cache
from pathlib import Path

from common import FILLERS, LEVELS, WORK
from marker import is_listed
import sys

from tagger import tag

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "stt-spike"))

DL = WORK / "466/dl"
# Trained on EWT train lowercased without punctuation, as the engine writes (tagger_eval.py compares it with the released model).
TAGGER = WORK / "466/train/engine-maxent.bin"
G8_THRESHOLD = 0.0
WN = next((DL / "x/wordnet").glob("*/dict"))
CMU = Path(__file__).resolve().parents[1] / "stt-spike/dl/cmudict/cmudict.dict"
SCOWL = Path(__file__).resolve().parents[1] / "llm-spike/scowl/scowl-2020.12.07/final"

WORD = re.compile(r"[A-Za-z][A-Za-z']*")
SUBJECT = {"i", "you", "he", "she", "it", "we", "they"}
MODAL = {"can", "could", "will", "would", "shall", "should", "may", "might", "must", "ca", "wo"}
DO = {"do", "does", "did"}
BETWEEN = {"not", "never", "just", "really", "also", "even", "only", "always", "still", "actually", "probably"}
POSSESSOR = {"my", "your", "his", "her", "our", "their", "the", "its"}
# WordNet sentence frames that need a direct object (verb.Framestext).
OBJECT_FRAMES = {5, 8, 9, 10, 11, 14, 15, 16, 17, 18, 19, 20, 21, 24, 25, 30, 31}
COMPARATIVE = {"more", "less", "rather", "other", "better", "worse", "fewer", "further", "older", "bigger", "smaller"}
INFORMAL_VERBS = {"dunno", "gonna", "wanna", "gotta", "reckon"}
PARTICLES = {"up", "out", "off", "on", "in", "down", "back", "over", "away", "around", "about", "through"}
NOT_BASE = {"had": "have", "has": "have", "was": "be", "were": "be", "is": "be", "are": "be", "been": "be", "being": "be"}


class WordNet:
    def __init__(self):
        self.lemmas = {"verb": set(), "noun": set()}
        self.frames = {}
        for pos in ("verb", "noun"):
            for line in open(WN / f"index.{pos}", encoding="utf8"):
                if not line.startswith(" "):
                    self.lemmas[pos].add(line.split(" ", 1)[0])
        for line in open(WN / "data.verb", encoding="utf8"):
            if line.startswith(" "):
                continue
            head, _, _ = line.partition("|")
            f = head.split()
            n_words = int(f[3], 16)
            words = [f[4 + 2 * i].lower() for i in range(n_words)]
            p = 4 + 2 * n_words
            p += 1 + 4 * int(f[p])
            frames = set()
            if p < len(f) and f[p].isdigit():
                for i in range(int(f[p])):
                    frames.add(int(f[p + 2 + 3 * i]))
            for w in words:
                self.frames.setdefault(w, set()).update(frames)
        self.person = set()
        lex = {}
        for line in open(WN / "data.noun", encoding="utf8"):
            if not line.startswith(" "):
                f = line.split(" ", 2)
                lex[f[0]] = f[1]
        for line in open(WN / "index.noun", encoding="utf8"):
            if not line.startswith(" "):
                f = line.split()
                if lex.get(f[-int(f[2])]) in ("18", "14"):
                    self.person.add(f[0])
        self.exc = {}
        for pos in ("verb", "noun"):
            for line in open(WN / f"{pos}.exc", encoding="utf8"):
                a, *b = line.split()
                if b:
                    self.exc.setdefault((pos, a), b[0])

    def base(self, word, pos="verb"):
        """WordNet's morphy for one word: the lemma, or None."""
        w = word.lower()
        if (pos, w) in self.exc:
            return self.exc[(pos, w)]
        if w in self.lemmas[pos]:
            return w
        rules = {"verb": [("s", ""), ("ies", "y"), ("es", "e"), ("es", ""), ("ed", "e"), ("ed", ""), ("ing", "e"), ("ing", "")],
                 "noun": [("s", ""), ("ses", "s"), ("xes", "x"), ("zes", "z"), ("ches", "ch"), ("shes", "sh"), ("men", "man"), ("ies", "y")]}[pos]
        for suf, rep in rules:
            if w.endswith(suf) and (w[: -len(suf)] + rep) in self.lemmas[pos]:
                return w[: -len(suf)] + rep
        return None

    def is_verb(self, word):
        return self.base(word, "verb") is not None

    def needs_object(self, word):
        b = self.base(word, "verb")
        fr = self.frames.get(b, set()) if b else set()
        return bool(fr) and fr <= OBJECT_FRAMES


@lru_cache(maxsize=1)
def wordnet():
    return WordNet()


@lru_cache(maxsize=1)
def vowel_start():
    out = {}
    for line in open(CMU, encoding="utf8"):
        w, *ph = line.split("#")[0].split()
        if "(" in w or not ph:
            continue
        out[w] = ph[0][0] in "AEIOU"
    return out


@lru_cache(maxsize=1)
def ambiguous_names():
    """Words SCOWL lists both as a name and as an ordinary word, for British English to level 70."""
    names, common = set(), set()
    for f in SCOWL.iterdir():
        cat, _, rest = f.name.partition("-")
        typ, _, lvl = rest.partition(".")
        if cat not in ("english", "british") or not lvl.isdigit() or int(lvl) > 70:
            continue
        ws = {w.strip() for w in f.read_text(encoding="latin-1").splitlines() if w.strip()}
        if typ in ("proper-names", "upper"):
            names |= {w.lower() for w in ws if w[:1].isupper() and w[1:].islower() and w.isalpha() and len(w) > 2}
        elif typ == "words":
            common |= {w for w in ws if w.islower()}
    return names & common


def tokens(text):
    """(token, start, end). Contractions stay whole, as the tagger was trained: "don't" is tagged AUX+PART."""
    return [(m.group(), m.start(), m.end()) for m in WORD.finditer(text)]


def bare(word):
    """The word without "n't": "didn't" is "did", "can't" is "can"."""
    w = word.lower()
    return {"can't": "can", "won't": "will", "shan't": "shall"}.get(w, w[:-3] if w.endswith("n't") else w)


def plural_of_noun(word):
    """The noun this plural belongs to, if it is a plural of a WordNet noun whose commonest sense is a person or group."""
    w = word.lower()
    if not w.endswith("s") or w.endswith("ss") or w.endswith("'s"):
        return None
    base = wordnet().base(w, "noun")
    return base if base and base != w and base in wordnet().person else None


def g1(toks, tags):
    """Speech can't tell "teacher's" from "teachers'"; the fix offers the singular, which is far commoner."""
    out = []
    for i in range(1, len(toks) - 1):
        w = toks[i][0].lower()
        if toks[i - 1][0].lower() in POSSESSOR and tags[i] == "NOUN" and tags[i + 1] == "NOUN" and plural_of_noun(w):
            out.append((toks[i][1], toks[i][2], toks[i][0][:-1] + "'s", "G1"))
    return out


def g2(toks, tags):
    out = []
    vs = vowel_start()
    for i in range(len(toks) - 1):
        art, nxt = toks[i][0].lower(), toks[i + 1][0].lower()
        if (art not in ("a", "an") or nxt not in vs or len(nxt) < 2 or tags[i] != "DET"
                or tags[i + 1] not in ("NOUN", "ADJ", "NUM", "PROPN", "ADV")):
            continue
        if (art == "a") == vs[nxt]:
            joined = next((j for j in (art + nxt, "an" + nxt) if is_listed(j, LEVELS, 50)), None)
            fix = joined or ("an" if art == "a" else "a") + " " + toks[i + 1][0]
            out.append((toks[i][1], toks[i + 1][2], fix, "G2"))
    return out


def g3(toks, tags):
    out = []
    wn = wordnet()
    for i, (w, s, e) in enumerate(toks):
        low = bare(w)
        if not (low in MODAL or low in DO or (low == "to" and tags[i] == "PART")):
            continue
        if low == "to" and j_ing(toks, i):
            continue
        j = i + 1
        while j < len(toks) and toks[j][0].lower() in BETWEEN:
            j += 1
        if j >= len(toks) or tags[j] not in ("VERB", "AUX") or "'" in toks[j][0]:
            continue
        v = toks[j][0].lower()
        base = NOT_BASE.get(v) or wn.base(v, "verb")
        if base and base != v and not (low in DO and (v in NOT_BASE or v in ("have", "be"))):
            out.append((toks[j][1], toks[j][2], base, "G3"))
    return out


AGREE = {("he", "don't"): "doesn't", ("she", "don't"): "doesn't", ("it", "don't"): "doesn't",
         ("he", "have"): "has", ("she", "have"): "has", ("it", "have"): "has",
         ("he", "are"): "is", ("she", "are"): "is", ("it", "are"): "is",
         ("he", "were"): "was", ("she", "were"): "was", ("it", "were"): "was",
         ("they", "is"): "are", ("we", "is"): "are", ("you", "is"): "are", ("i", "is"): "am",
         ("they", "was"): "were", ("we", "was"): "were", ("you", "was"): "were",
         ("they", "has"): "have", ("we", "has"): "have", ("you", "has"): "have", ("i", "has"): "have",
         ("they", "doesn't"): "don't", ("we", "doesn't"): "don't", ("you", "doesn't"): "don't", ("i", "doesn't"): "don't"}


def g4(toks, tags):
    out = []
    words_ = [(w.lower(), s, e) for w, s, e in toks]
    i = 0
    while i < len(words_) - 1:
        subj = words_[i][0]
        verb, vs, ve = words_[i + 1]
        if (subj, verb) in AGREE and (i == 0 or tags[i - 1] not in ("VERB", "ADP", "AUX")):
            out.append((vs, ve, AGREE[(subj, verb)], "G4"))
        i += 1
    return out


@lru_cache(maxsize=1)
def verb_sounds():
    """Common words (word list level 50 or below) that WordNet knows as verbs, with their pronunciations."""
    from phrases import load_prons
    prons = load_prons()
    wn = wordnet()
    return {w: prons[w] for w, lvl in LEVELS.items() if lvl <= 50 and w in prons and w.isalpha() and wn.is_verb(w)}


@lru_cache(maxsize=1)
def trigram():
    from kn import load
    return load()


G5_FIT_WEIGHT = 0.25


def sound_alike_verb(word, before, after, budget=1.5):
    """The verb that best combines sounding like the word with fitting between its neighbours in the conversational
    trigram (#455): phonetic distance minus G5_FIT_WEIGHT times the log10 probability."""
    from phrases import distance, load_prons
    target = load_prons().get(word.lower())
    if not target:
        return None
    best = []
    for w, ps in verb_sounds().items():
        if w == word.lower():
            continue
        d = min(distance(t, p) for t in target for p in ps)
        if d <= budget:
            lm = trigram()
            fit = lm.logp(w, before[-2:]) + (lm.logp(after[0], before[-1:] + [w]) if after else 0)
            best.append((d - G5_FIT_WEIGHT * fit, w))
    return min(best)[1] if best else None


def g5(toks, tags):
    out = []
    wn = wordnet()
    for i, (w, s, e) in enumerate(toks):
        low = w.lower()
        prev = [t[0].lower() for t in toks[max(0, i - 4):i]]
        ptags = tags[max(0, i - 4):i]
        subject = lambda k: len(prev) >= k and prev[-k] in SUBJECT and (len(prev) == k or ptags[-k - 1] not in ("VERB", "AUX", "ADP"))
        slot = subject(1) or (prev[-1:] and prev[-1] in MODAL) or (prev[-2:] in (["kind", "of"], ["sort", "of"]) and subject(3))
        nxt_word = toks[i + 1][0].lower() if i + 1 < len(toks) else None
        if (not slot or not low.isalpha() or low in SUBJECT or low in MODAL or low in DO or low in INFORMAL_VERBS
                or (low in ("kind", "sort") and nxt_word == "of")):
            continue
        nxt = tags[i + 1] if i + 1 < len(toks) else None
        if tags[i] in ("ADV", "AUX", "PART", "ADP", "PRON", "DET", "CCONJ", "SCONJ", "INTJ", "ADJ", "NUM"):
            continue
        before = [t[0].lower() for t in toks[max(0, i - 2):i]]
        after = [t[0].lower() for t in toks[i + 1:i + 2]]
        if not wn.is_verb(low) and tags[i] in ("NOUN", "PROPN", "VERB", "X"):
            out.append((s, e, sound_alike_verb(low, before, after), "G5"))
        elif (tags[i] == "VERB" and wn.needs_object(low) and nxt not in ("DET", "PRON", "NOUN", "PROPN", "ADJ", "NUM")
              and nxt_word not in PARTICLES):
            out.append((s, e, sound_alike_verb(low, before, after), "G5"))
    return out


def g6(toks, tags):
    out = []
    lows = [t[0].lower() for t in toks]
    for i, w in enumerate(lows):
        nxt = lows[i + 1] if i + 1 < len(lows) else None
        ntag = tags[i + 1] if i + 1 < len(lows) else None
        s, e = toks[i][1], toks[i][2]
        fix = None
        if w == "its" and ntag in ("DET", "AUX", "ADV", "PRON") or (w == "its" and nxt and nxt.endswith("ing")):
            fix = "it's"
        elif w == "it's" and nxt == "own":
            fix = "its"
        elif w == "your" and (ntag in ("DET", "AUX") or nxt in ("going", "gonna", "not", "welcome", "right", "joking")):
            fix = "you're"
        elif w == "there" and ntag == "NOUN" and tags[i] == "PRON" and i > 0 and lows[i - 1] not in ("is", "are", "was", "were"):
            fix = "their"
        elif w == "their" and ntag in ("AUX",):
            fix = "there"
        elif w == "then" and i > 0 and (lows[i - 1] in COMPARATIVE or (tags[i - 1] == "ADJ" and lows[i - 1].endswith("er"))):
            fix = "than"
        elif w == "of" and i > 0 and lows[i - 1] in MODAL and ntag in ("VERB", "AUX"):
            fix = "have"
        elif w == "to" and nxt in ("much", "many") and (i + 2 >= len(lows) or tags[i + 2] in ("NOUN", "ADV", "ADP", "PRON", "DET")):
            fix = "too"
        if fix:
            out.append((s, e, fix, "G6"))
    return out


def g7(toks, tags):
    out = []
    lows = [t[0].lower() for t in toks]
    for i in range(1, len(toks) - 2):
        if tags[i] == "AUX" and tags[i + 1] == "AUX" and lows[i + 2] in SUBJECT and lows[i - 1] not in (
                "what", "why", "how", "where", "when", "who", "which", "if", "and", "but", "so", "or"):
            out.append((toks[i][1], toks[i + 2][2], None, "G7"))
    return out


NAME_PRIOR = {}
NAME_PRIOR_MIN = 0.5


def name_prior(sentences):
    """Per word, how often it is capitalised away from the start of a sentence in cased text, smoothed:
    (capitalised + 1) / (seen + 2). Unseen words get 0.5."""
    cap, seen = {}, {}
    for ws in sentences:
        for w in ws[1:]:
            if w.isalpha():
                k = w.lower()
                seen[k] = seen.get(k, 0) + 1
                cap[k] = cap.get(k, 0) + (w[0].isupper() and w[1:].islower())
    return {k: (cap[k] + 1) / (n + 2) for k, n in seen.items()}


def g8(toks, tags, conf, threshold=G8_THRESHOLD):
    names = ambiguous_names()
    return [(s, e, w[:1].upper() + w[1:], "G8") for (w, s, e), t, c in zip(toks, tags, conf)
            if t == "PROPN" and c >= threshold and w.lower() in names and w.islower()
            and NAME_PRIOR.get(w.lower(), 0.5) >= NAME_PRIOR_MIN]


def j_ing(toks, i):
    """After "to", a verb in -ing is usually a gerund after the preposition: "looking forward to going"."""
    return i + 1 < len(toks) and toks[i + 1][0].lower().endswith("ing")


RULES = {"G1": g1, "G2": g2, "G3": g3, "G4": g4, "G5": g5, "G6": g6, "G7": g7}


def fluent(toks):
    """Drops fillers and immediate repeats, which speech is full of and grammar rules misread."""
    out = []
    for t in toks:
        low = t[0].lower()
        if low in FILLERS or (out and out[-1][0].lower() == low):
            continue
        out.append(t)
    return out


def check_all(texts):
    """Every rule's marks for each text, tagging all texts in one batch."""
    toks = [fluent(tokens(t)) for t in texts]
    tagged = tag([[w for w, _, _ in ts] for ts in toks], TAGGER, probs=True)
    out = []
    for ts, tc in zip(toks, tagged):
        tg, conf = [t for t, _ in tc], [c for _, c in tc]
        out.append({**{name: rule(ts, tg) for name, rule in RULES.items()}, "G8": g8(ts, tg, conf)})
    return out


LT_DIR = next((DL / "x/languagetool").glob("LanguageTool-*"))
LT_SKIP_CATEGORIES = {"CASING", "PUNCTUATION", "TYPOGRAPHY", "STYLE", "REDUNDANCY", "PLAIN_ENGLISH", "MISC"}
LT_SKIP_RULES = {"MORFOLOGIK_RULE_EN_GB", "EN_CONTRACTION_SPELLING"}


def languagetool(texts):
    """Per text, LanguageTool's default British English rules ("LTall") and its grammar rules alone ("LT"): casing,
    punctuation, style and spelling are left out of "LT", since shown text is lowercase and unpunctuated and spelling is
    the existing marker's job. Results are cached, since LanguageTool is slow."""
    cache_file = WORK / "466/lt-cache.json"
    cache = json.loads(cache_file.read_text()) if cache_file.exists() else {}
    todo = sorted({t for t in texts if t not in cache})
    if todo:
        for t, line in zip(todo, _languagetool(todo)):
            cache[t] = line
        cache_file.write_text(json.dumps(cache))
    res = []
    for t in texts:
        every = [(s, e, fix or None, f"LT:{cat}:{rule}") for s, e, cat, rule, fix in cache[t]]
        res.append({"LTall": every, "LT": [m for m in every if m[3].split(":")[1] not in LT_SKIP_CATEGORIES
                                               and m[3].split(":")[2] not in LT_SKIP_RULES]})
    return res


def _languagetool(texts):
    out = subprocess.run(["java", "-Xmx3g", "-cp", f"{LT_DIR / 'languagetool.jar'}:{LT_DIR / 'libs'}/*", str(Path(__file__).with_name("LT.java"))],
                         input="\n".join(t.replace("\n", " ") for t in texts) + "\n", capture_output=True, text=True, check=True).stdout
    res = []
    for line in out.split("\n")[:len(texts)]:
        res.append([(int(s), int(e), cat, rule, fix) for s, e, cat, rule, fix in (m.split("\t") for m in filter(None, line.split("|")))])
    if len(res) != len(texts):
        raise RuntimeError(f"LanguageTool returned {len(res)} lines for {len(texts)} texts")
    return res
