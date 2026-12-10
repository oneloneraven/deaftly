"""Spike #448: split EdAcc into dev and test by conversation, balanced by accent, seed 448. Writes work/split.json."""
import collections
import json
import random

from common import SEED, WORK, conversation, load_meta


FAMILIES = {
    "UK and Ireland": {"Scottish English", "Southern British English", "Irish English"},
    "Africa": {"Nigerian English", "Kenyan English", "Ghanain English"},
    "Caribbean": {"Jamaican English"},
    "South Asia": {"Indian English"},
    "East and South East Asia": {"Vietnamese", "Chinese", "Indonesian"},
}


def family(accents):
    """The conversation's stratum: the family of its first non-US accent, else Europe and other."""
    for accent, _ in accents.most_common():
        for name, members in FAMILIES.items():
            if accent in members:
                return name
    return "Europe, US and other"


def main():
    meta = [m for m in load_meta().values() if m["set"] == "edacc"]
    convs = collections.defaultdict(lambda: {"accents": collections.Counter(), "n": 0})
    for m in meta:
        c = convs[conversation(m)]
        c["accents"][m["accent"]] += 1
        c["n"] += 1
    rng = random.Random(SEED)
    split, sizes = {}, {"dev": 0, "test": 0}
    by_family = collections.defaultdict(list)
    for k in sorted(convs):
        by_family[family(convs[k]["accents"])].append(k)
    for fam in sorted(by_family):
        ks = by_family[fam]
        rng.shuffle(ks)
        ks.sort(key=lambda k: -convs[k]["n"])
        local = {"dev": 0, "test": 0}
        for k in ks:
            # Largest first to whichever side of this family is smaller; ties go to the smaller side overall.
            side = min(("dev", "test"), key=lambda s: (local[s], sizes[s]))
            split[k] = side
            local[side] += convs[k]["n"]
            sizes[side] += convs[k]["n"]
    json.dump(split, open(WORK / "split.json", "w"), indent=1, sort_keys=True)
    for side in ("dev", "test"):
        ks = [k for k in split if split[k] == side]
        acc = collections.Counter()
        for k in ks:
            acc.update(convs[k]["accents"])
        print(side, len(ks), "conversations", sum(convs[k]["n"] for k in ks), "segments", dict(acc.most_common()))


if __name__ == "__main__":
    main()
