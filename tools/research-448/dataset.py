"""Spike #448: join the phone's results with the clip references and the dev/test split.

Each row is one clip: its reference, every message the app sent for it (shown text, beam hypotheses with scores, marks),
and the previous clip's shown text from the same EdAcc conversation, as context a correction step could use.
"""
import json
import re

from common import WORK, conversation, load_meta, load_phone, results_path


def segment_index(clip):
    m = re.match(r"edacc\.(test-\d+)-of-\d+-[0-9a-f]+-(\d+)$", clip)
    return (m.group(1), int(m.group(2))) if m else None


def load(results=("vctk-results.jsonl", "edacc-results.jsonl")):
    meta = load_meta()
    split = json.load(open(WORK / "split.json"))
    rows = []
    for name in results:
        if not results_path(name).exists():
            continue
        for r in load_phone(name):
            m = meta[r["clip"]]
            cluster = conversation(m)
            rows.append({
                "clip": r["clip"], "set": m["set"], "condition": m["condition"], "accent": m["accent"],
                "speaker": m["speaker"], "cluster": cluster, "ref": m["ref"], "audio_s": m["audio_s"],
                "part": split.get(cluster, "vctk") if m["set"] == "edacc" else "vctk",
                "messages": r["messages"], "rtf": r["rtf"], "slowest_chunk_us": r["slowest_chunk_us"],
                "pss_kb": r["pss_kb"], "load_ms": r["load_ms"],
            })
    # Context: what the engine wrote for the previous segment of the same EdAcc file, if it belongs to the same
    # conversation. Taken from the #398 desktop run of the same model (greedy search), which covers every segment, so
    # context doesn't depend on which phone results exist yet.
    host = host_transcripts()
    for r in rows:
        r["context"] = ""
        seg = segment_index(r["clip"])
        if seg:
            prev = host.get(f"{seg[0]}-{seg[1] - 1}")
            if prev and prev["speaker"].rsplit("-", 1)[0] == r["cluster"]:
                r["context"] = prev["hyp"].strip().lower()
    return rows


def host_transcripts():
    import glob

    out = {}
    for f in glob.glob(str(WORK.parents[1] / "stt-spike/results/edacc/*.json")):
        for x in json.load(open(f)):
            m = re.match(r"(test-\d+)-of-\d+-[0-9a-f]+-(\d+)$", x["id"])
            out[f"{m.group(1)}-{m.group(2)}"] = x
    return out


def shown(row):
    return " ".join(m["text"] for m in row["messages"])
