import json, re, subprocess, sys
from pathlib import Path

HERE = Path(__file__).parent
scowl = Path(sys.argv[1]) / "final"

dump = subprocess.run("aspell -d en_GB dump master | aspell -l en expand", shell=True, capture_output=True, text=True, check=True).stdout
(HERE / "words-en_GB.txt").write_text("\n".join(sorted({w.lower() for w in dump.split()})) + "\n")

tier = {}
for f in scowl.iterdir():
    m = re.match(r"(english|british|british_variant_1)-(words|contractions|upper|proper-names)\.(\d+)$", f.name)
    if m:
        for w in f.read_text(encoding="latin-1").split("\n"):
            w = w.strip().lower()
            if w and w.isascii():
                tier[w] = min(int(m.group(3)), tier.get(w, 99))
json.dump(tier, open(HERE / "tiers.json", "w"))
