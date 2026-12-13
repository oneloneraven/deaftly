"""Spike #466: tagger accuracy on EWT, as written and in engine form, overall, on names, and on name/word clashes."""
import json
import sys

from common import WORK
from ewt import engine_form, sentences
from grammar import ambiguous_names
from tagger import MODEL, tag


def evaluate(model, split):
    amb = ambiguous_names()
    out = {}
    for form, ss in (("written", sentences(split)), ("engine", engine_form(sentences(split)))):
        pred = tag([[w for w, _ in s] for s in ss], model)
        pairs = [(w, g, p) for s, t in zip(ss, pred) for (w, g), p in zip(s, t) if g != "PUNCT"]
        names = [x for x in pairs if x[1] == "PROPN"]
        clash = [x for x in names if x[0].lower() in amb]
        ordinary = [x for x in pairs if x[1] != "PROPN" and x[0].lower() in amb]
        out[form] = {"accuracy": sum(g == p for _, g, p in pairs) / len(pairs), "tokens": len(pairs),
                     "names_found": sum(p == "PROPN" for *_, p in names) / len(names), "names": len(names),
                     "clash_names_found": sum(p == "PROPN" for *_, p in clash) / len(clash), "clash_names": len(clash),
                     "ordinary_called_name": sum(p == "PROPN" for *_, p in ordinary), "ordinary": len(ordinary)}
    return out


if __name__ == "__main__":
    split = sys.argv[1]
    models = {"released": MODEL, **{p.stem: p for p in sorted((WORK / "466/train").glob("*.bin"))}}
    res = {name: evaluate(m, split) for name, m in models.items()}
    (WORK / f"466/tagger-{split}.json").write_text(json.dumps(res, indent=1))
    for name, r in res.items():
        for form, x in r.items():
            print(f"{name:16} {form:8} acc {100*x['accuracy']:.1f}%  names found {100*x['names_found']:.1f}% of {x['names']}"
                  f"  clash names found {100*x['clash_names_found']:.1f}% of {x['clash_names']}  ordinary called name {x['ordinary_called_name']} of {x['ordinary']}")
