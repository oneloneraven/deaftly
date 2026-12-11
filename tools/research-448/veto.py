"""Spike #455: the context veto against the shipped trade-off curve (docs/spikes/455-context-veto-fresh-data/plan.md).

Usage:
  veto.py check     reproduce the phone's marks on the validation split
  veto.py tune      shipped curve and veto grids on EdAcc test (tuning); writes work/veto-tune.json
  veto.py final     chosen settings on the validation split and VCTK; writes work/veto-final.json
"""
import copy
import json
import sys

import numpy as np

from common import LEVELS, WORK, conversation, load_phone
from context import Context, compare, heard_words, rates
from dataset import load
from kn import load as load_ami
from marker import MARGINS, WORD, differences, is_word, merged

MARGIN_GRID = [round(0.05 * i, 2) for i in range(41)]
THETA2 = (-1, -0.5, 0, 0.25, 0.5, 1, 1.5, 2, 3)
ABBREVIATIONS = ("tv tvs uk usa mr mrs ms dr covid cv cd cds dvd bbc nhs gp eu fbi pc dj diy etc vs pm rpg fps app apps "
                 "tech hr ceo ai sms atm").split()


class AmiContext(Context):
    def __init__(self):
        self.lm = load_ami()


def validation_rows():
    meta = {m["clip"]: m for m in map(json.loads, open(WORK / "corpus-val/meta.jsonl"))}
    rows = []
    for r in load_phone("edaccval-results.jsonl"):
        m = meta[r["clip"]]
        rows.append({"clip": r["clip"], "set": "edaccval", "cluster": conversation(dict(m, set="edacc")), "ref": m["ref"],
                     "part": "val", "messages": r["messages"]})
    return rows


def parts():
    rows = load()
    return {"tune": [r for r in rows if r["part"] in ("dev", "test")], "vctk": [r for r in rows if r["part"] == "vctk"]}


def prepare(m, levels=LEVELS):
    """Per message: made-up-word spans and, per hypothesis, its score gap below the top and its difference spans."""
    tokens = list(WORD.finditer(m["text"]))
    heard = [t.group().lower() for t in tokens]
    top = max((h["score"] for h in m["hypotheses"]), default=None)
    best = " ".join(heard)
    unknown = [(i, i, {1}) for i, w in enumerate(heard) if not is_word(w, levels)]
    diffs = [(top - h["score"], [(f, l, {2}) for f, l, _ in differences(heard, [w for w in h["text"].split(" ") if w])])
             for h in m["hypotheses"] if h["text"].strip() and h["text"] != best]
    return tokens, unknown, diffs


def spans_at(prep, margin):
    tokens, unknown, diffs = prep
    unsure = list(unknown)
    if margin is not None:
        for gap, d in diffs:
            if gap <= margin:
                unsure += d
    return [{"start": tokens[f].start(), "end": tokens[l].end(), "first": f, "last": l, "rules": r} for f, l, r in merged(unsure)]


def with_marks(rows, preps, margin, keep=None):
    """Rows whose Tight marks are the shipped rules at this margin, minus spans keep() rejects."""
    out = []
    for r, ps in zip(rows, preps):
        r2 = copy.copy(r)
        r2["messages"] = []
        for m, p in zip(r["messages"], ps):
            spans = [s for s in spans_at(p, margin) if keep is None or keep(m, s)]
            m2 = dict(m, marks=dict(m["marks"], Tight=[{"start": s["start"], "end": s["end"], "alternatives": []} for s in spans]))
            r2["messages"].append(m2)
        out.append(r2)
    return out


def preps_for(rows, levels=LEVELS):
    return [[prepare(m, levels) for m in r["messages"]] for r in rows]


def check(rows):
    """Share of messages whose recomputed spans equal the phone's, per level."""
    preps = preps_for(rows)
    out = {}
    for level, margin in (("UnknownWords", None), ("Tight", MARGINS["Tight"]), ("Medium", MARGINS["Medium"])):
        same = total = 0
        for r, ps in zip(rows, preps):
            for m, p in zip(r["messages"], ps):
                total += 1
                same += [(s["start"], s["end"]) for s in spans_at(p, margin)] == [(s["start"], s["end"]) for s in m["marks"][level]]
        out[level] = (same, total)
    return out


def curve(rows, preps):
    pts = [{"margin": None, **rates(with_marks(rows, preps, None))}]
    for g in MARGIN_GRID:
        pts.append({"margin": g, **rates(with_marks(rows, preps, g))})
    return pts


def veto_features(rows, preps, ctx, level):
    """Context scores for each disagreement-only span at this level, keyed by message and span, with recorded alternatives."""
    feats = {}
    for ri, (r, ps) in enumerate(zip(rows, preps)):
        for mi, (m, p) in enumerate(zip(r["messages"], ps)):
            recorded = {(s["start"], s["end"]): s["alternatives"] for s in m["marks"][level]}
            heard = heard_words(m["text"])
            for s in spans_at(p, MARGINS[level]):
                key = (s["start"], s["end"])
                if s["rules"] != {2} or key not in recorded:
                    continue
                alts = [heard_words(a) for a in recorded[key] if heard_words(a)]
                feats[(ri, mi, key)] = (ctx.score(heard, s["first"], s["last"]),
                                        max((ctx.score(heard, s["first"], s["last"], a) for a in alts), default=None))
    return feats


def vetoed_rows(rows, preps, level, feats, t1, t2):
    index = {id(m): (ri, mi) for ri, r in enumerate(rows) for mi, m in enumerate(r["messages"])}

    def keep(m, s):
        f = feats.get((*index[id(m)], (s["start"], s["end"])))
        if f is None:
            return True
        shown, alt = f
        return not (shown >= t1 and (alt is None or shown - alt >= t2))
    return with_marks(rows, preps, MARGINS[level], keep)


def matched(pts, fa):
    """Nearest shipped margin by false-alarm rate; the made-up-words level is excluded (D166: no comparison across the gap)."""
    return min((p for p in pts if p["margin"] is not None), key=lambda p: (abs(p["false_alarm"] - fa), p["margin"]))


def line(pts, fa):
    """Errors marked on the straight line between the made-up-words level and margin 0, for settings inside the gap."""
    a, b = pts[0], next(p for p in pts if p["margin"] == 0)
    return a["errors_marked"] + (fa - a["false_alarm"]) * (b["errors_marked"] - a["errors_marked"]) / (b["false_alarm"] - a["false_alarm"])


def contexts():
    return {"audiobook": Context(), "conversational": AmiContext()}


def tune():
    rows = parts()["tune"]
    preps = preps_for(rows)
    pts = curve(rows, preps)
    out = {"curve": pts, "grid": [], "chosen": {}}
    print("curve", [(p["margin"], round(p["false_alarm"], 5), round(p["errors_marked"], 5)) for p in pts], flush=True)
    for lm_name, ctx in contexts().items():
        for level in ("Tight", "Medium"):
            feats = veto_features(rows, preps, ctx, level)
            shown = [f[0] for f in feats.values()]
            t1s = [float(np.percentile(shown, p)) for p in range(10, 100, 10)]
            name = f"{lm_name}-{level}"
            grid = []
            for t1 in t1s:
                for t2 in THETA2:
                    r = rates(vetoed_rows(rows, preps, level, feats, t1, t2))
                    m = matched(pts, r["false_alarm"])
                    grid.append({"variant": name, "t1": t1, "t2": t2, **r, "matched_margin": m["margin"],
                                 "matched_errors_marked": m["errors_marked"], "gain": r["errors_marked"] - m["errors_marked"]})
            out["grid"] += grid
            floor = next(p for p in pts if p["margin"] == 0)["false_alarm"]
            measured = [g for g in grid if g["false_alarm"] >= floor]
            out["chosen"][name] = max(measured, key=lambda g: (round(g["gain"], 12), g["t1"], g["t2"]))
            gap = [dict(g, line_errors_marked=line(pts, g["false_alarm"])) for g in grid if g["false_alarm"] < floor]
            for g in gap:
                g["line_gain"] = g["errors_marked"] - g["line_errors_marked"]
            out.setdefault("gap_chosen", {})[name] = max(gap, key=lambda g: (round(g["line_gain"], 12), g["t1"], g["t2"])) if gap else None
            print(name, json.dumps(out["chosen"][name]), json.dumps(out["gap_chosen"][name]), flush=True)
    json.dump(out, open(WORK / "veto-tune.json", "w"), indent=1)


def final():
    tuned = json.load(open(WORK / "veto-tune.json"))
    p = parts()
    sets = {"val": validation_rows(), "vctk": p["vctk"]}
    abbreviated = dict(LEVELS, **{w: 0 for w in ABBREVIATIONS})
    out = {"chosen": tuned["chosen"], "curve": {}, "results": {}}
    ctxs = contexts()
    for part, rows in sets.items():
        preps = preps_for(rows)
        out["curve"][part] = curve(rows, preps)
        tight = with_marks(rows, preps, MARGINS["Tight"])
        v1 = with_marks(rows, preps_for(rows, abbreviated), MARGINS["Tight"])
        out["results"].setdefault("V1", {})[part] = compare(rows, tight, v1)
        print(part, "V1", json.dumps(out["results"]["V1"][part]), flush=True)
        for name, g in tuned["chosen"].items():
            lm_name, level = name.split("-")
            feats = veto_features(rows, preps, ctxs[lm_name], level)
            new = vetoed_rows(rows, preps, level, feats, g["t1"], g["t2"])
            base = with_marks(rows, preps, g["matched_margin"])
            out["results"].setdefault(name, {})[part] = compare(rows, base, new)
            print(part, name, json.dumps(out["results"][name][part]), flush=True)
            gg = tuned["gap_chosen"].get(name)
            if gg:
                r = rates(vetoed_rows(rows, preps, level, feats, gg["t1"], gg["t2"]))
                out.setdefault("gap", {}).setdefault(name, {})[part] = {
                    **r, "line_errors_marked": line(out["curve"][part], r["false_alarm"]),
                    "line_gain": r["errors_marked"] - line(out["curve"][part], r["false_alarm"])}
                print(part, name, "gap", json.dumps(out["gap"][name][part]), flush=True)
    json.dump(out, open(WORK / "veto-final.json", "w"), indent=1)


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "check":
        print(check(validation_rows()))
    else:
        {"tune": tune, "final": final}[cmd]()
