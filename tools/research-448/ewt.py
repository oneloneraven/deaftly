"""Spike #466: UD EWT sentences as (token, tag) with contractions joined, as OpenNLP's released English model was trained."""
from tagger import DL


def sentences(split):
    out, cur, multi = [], [], {}
    for line in open(DL / f"ewt/en_ewt-ud-{split}.conllu", encoding="utf8"):
        if not line.strip():
            if cur:
                out.append(cur)
            cur, multi = [], {}
            continue
        if line.startswith("#"):
            continue
        f = line.split("\t")
        if "." in f[0]:
            continue
        if "-" in f[0]:
            multi = {"form": f[1], "end": int(f[0].split("-")[1]), "tags": []}
            continue
        if multi:
            multi["tags"].append(f[3])
            if int(f[0]) == multi["end"]:
                cur.append((multi["form"], "+".join(multi["tags"])))
                multi = {}
            continue
        cur.append((f[1], f[3]))
    return out


def engine_form(sents):
    """Lowercased, with punctuation and symbols removed: how the speech engine writes."""
    return [s2 for s2 in ([(w.lower(), t) for w, t in s if t not in ("PUNCT", "SYM")] for s in sents) if s2]
