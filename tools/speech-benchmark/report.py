"""Summarises a speech benchmark run. Usage: report.py RESULTS.tsv MANIFEST.json DEVICE.txt"""
import csv
import json
import re
import statistics
import sys

CONTRACTIONS = {"there'll": "there will", "i'm": "i am", "it's": "it is", "don't": "do not", "we're": "we are",
                "they're": "they are", "can't": "cannot", "won't": "will not", "isn't": "is not", "that's": "that is",
                "we'll": "we will", "i'll": "i will", "you're": "you are", "didn't": "did not", "doesn't": "does not",
                "wasn't": "was not", "i've": "i have", "we've": "we have", "couldn't": "could not",
                "wouldn't": "would not", "aren't": "are not", "there's": "there is", "let's": "let us",
                "he's": "he is", "she's": "she is", "what's": "what is", "haven't": "have not",
                "shouldn't": "should not"}


def words(text):
    text = re.sub(r"[^a-z0-9' ]+", " ", text.lower().replace("’", "'"))
    return " ".join(CONTRACTIONS.get(w, w) for w in text.split()).replace("can not", "cannot").split()


def errors(ref, hyp):
    row = list(range(len(hyp) + 1))
    for i, r in enumerate(ref, 1):
        nxt = [i]
        for j, h in enumerate(hyp, 1):
            nxt.append(min(row[j - 1] + (r != h), row[j] + 1, nxt[j - 1] + 1))
        row = nxt
    return row[-1]


def p95(values):
    return sorted(values)[int(0.95 * (len(values) - 1))] if values else 0


def main(results, manifest, device):
    refs = {c["id"]: words(c["text"]) for c in json.load(open(manifest))}
    rows = [r for r in csv.DictReader(open(results), delimiter="\t") if r["text"] is not None]
    info = dict(line.strip().split("=", 1) for line in open(device) if "=" in line)
    counts = sorted({int(r["paths"]) for r in rows})
    by = {n: [r for r in rows if int(r["paths"]) == n] for n in counts}
    texts = {n: {(r["condition"], r["clip"]): r["text"] for r in by[n]} for n in counts}

    print(f"## Speech benchmark: {info.get('model')}\n")
    print(f"{info.get('soc')}, Android {info.get('android')}, {int(info.get('ram_kb', 0)) / 1024 ** 2:.1f} GB RAM, commit {info.get('commit')}.\n")
    print("| | " + " | ".join(f"{n} path{'s' if n > 1 else ''}" for n in counts) + " |")
    print("|---|" + "---|" * len(counts))

    def line(label, values):
        print(f"| {label} | " + " | ".join(values) + " |")

    base = counts[0]
    line("Clips", [str(len(by[n])) for n in counts])
    line(f"Messages identical to {base} path{'s' if base > 1 else ''}",
         [str(sum(texts[n][k] == texts[base][k] for k in texts[base])) + f" of {len(texts[base])}" if n != base else "" for n in counts])
    line("No message sent", [str(sum(not r["text"] for r in by[n])) for n in counts])
    wer = {n: sum(errors(refs[r["clip"]], words(r["text"])) for r in by[n]) / sum(len(refs[r["clip"]]) for r in by[n]) for n in counts}
    line("Word error rate", [f"{wer[n]:.1%}" for n in counts])
    line("Hypotheses per message", [f"{min(int(r['hypotheses']) for r in by[n])} to {max(int(r['hypotheses']) for r in by[n])}" for n in counts])
    line("Real-time factor, mean", [f"{statistics.mean(float(r['real_time_factor']) for r in by[n]):.3f}" for n in counts])
    line("Slowest 100 ms chunk per clip, 95th percentile", [f"{p95([int(r['slowest_chunk_us']) for r in by[n]]) / 1000:.0f} ms" for n in counts])
    line("Slowest 100 ms chunk, worst", [f"{max(int(r['slowest_chunk_us']) for r in by[n]) / 1000:.0f} ms" for n in counts])
    ends = {n: [int(e) for r in by[n] for e in r["endpoint_us"].split()] for n in counts}
    line("Chunk that ends a message, median", [f"{statistics.median(ends[n]) / 1000:.0f} ms" if ends[n] else "" for n in counts])
    line("App memory, PSS max", [f"{max(int(r['pss_kb']) for r in by[n]) / 1024:.0f} MB" for n in counts])

    print("\nWord error rate by condition:\n")
    conditions = sorted({r["condition"] for r in rows})
    print("| Condition | " + " | ".join(f"{n} path{'s' if n > 1 else ''}" for n in counts) + " |")
    print("|---|" + "---|" * len(counts))
    for c in conditions:
        vals = []
        for n in counts:
            sub = [r for r in by[n] if r["condition"] == c]
            vals.append(f"{sum(errors(refs[r['clip']], words(r['text'])) for r in sub) / sum(len(refs[r['clip']]) for r in sub):.1%}")
        line(c, vals)


if __name__ == "__main__":
    main(*sys.argv[1:4])
