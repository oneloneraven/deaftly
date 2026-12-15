"""Transcript workbench: replay debug recordings and correct what the app showed, on this laptop only.

Recordings and corrections are kept outside the repository, in ~/.local/share/deaftly/workbench (or WORKBENCH_DIR).

  python3 tools/workbench/workbench.py pull     copy recording sessions from the phone over adb
  python3 tools/workbench/workbench.py serve    open the workbench at http://127.0.0.1:8765
  python3 tools/workbench/workbench.py export   write corrected messages as rows for tools/research-448
"""
import argparse
import difflib
import http.server
import io
import json
import os
import re
import shutil
import subprocess
import sys
import wave
from pathlib import Path

HERE = Path(__file__).resolve().parent
WORK = Path(os.environ.get("WORKBENCH_DIR") or Path(os.environ.get("XDG_DATA_HOME") or Path.home() / ".local/share") / "deaftly/workbench")
SESSIONS = WORK / "sessions"
ANNOTATIONS = WORK / "annotations"
PHONE = "/sdcard/Android/data/com.oneloneraven.deaftly.debug/files/recordings"
SESSION_NAME = re.compile(r"^\d{8}-\d{6}-\d{3}-[a-z]+$")
PAD_SECONDS = 0.25
LEAD_SECONDS = 1.5
LEVELS = ("UnknownWords", "Tight", "Medium")
TAGS = ("grammar", "garble", "false start", "other")


def adb():
    return os.environ.get("ADB") or shutil.which("adb") or str(Path.home() / "Android/Sdk/platform-tools/adb")


def pull(_args):
    SESSIONS.mkdir(parents=True, exist_ok=True)
    listing = subprocess.run([adb(), "shell", "ls", PHONE], capture_output=True, text=True, check=True).stdout.split()
    names = [n for n in listing if SESSION_NAME.match(n)]
    new = [n for n in names if not (SESSIONS / n / "events.jsonl").exists()]
    for n in new:
        subprocess.run([adb(), "pull", f"{PHONE}/{n}", str(SESSIONS)], check=True, capture_output=True)
    print(f"{len(names)} sessions on the phone, {len(new)} copied, {len(names) - len(new)} already here")


def sessions():
    if not SESSIONS.exists():
        return []
    return sorted(p.name for p in SESSIONS.iterdir() if SESSION_NAME.match(p.name) and (p / "events.jsonl").exists())


def messages(name):
    """Messages as the app showed them, in order, each with the span of audio that produced it."""
    events = []
    for line in (SESSIONS / name / "events.jsonl").read_text().splitlines():
        try:
            events.append(json.loads(line))
        except json.JSONDecodeError:
            continue
    rate = next((e["sampleRate"] for e in events if e.get("type") == "start"), 16000)
    utterances = [e for e in events if e.get("type") == "utterance"]
    stage = "cleaned" if any(e.get("stage") == "cleaned" for e in utterances) else "raw"
    out = []
    begin, first_partial = 0, None
    for e in events:
        if e.get("type") == "partial" and e.get("stage") == stage and first_partial is None:
            first_partial = e["sample"]
        elif e.get("type") == "utterance" and e.get("stage") == stage:
            start = begin if first_partial is None else max(begin, first_partial - int(LEAD_SECONDS * rate))
            out.append({"id": len(out), "text": e["text"], "hypotheses": e.get("hypotheses", []), "levels": {},
                        "shownLevel": None, "start": start, "end": e["sample"], "rate": rate})
            begin, first_partial = e["sample"], None
        elif e.get("type") == "marks" and out and e.get("text") == out[-1]["text"]:
            out[-1]["levels"] = e.get("levels", {})
            out[-1]["shownLevel"] = e.get("shown")
    return [m for m in out if m["text"].strip()]


def annotations(name):
    path = ANNOTATIONS / f"{name}.json"
    return json.loads(path.read_text()) if path.exists() else {}


def save_annotation(name, index, value):
    ANNOTATIONS.mkdir(parents=True, exist_ok=True)
    data = annotations(name)
    data[str(index)] = value
    path = ANNOTATIONS / f"{name}.json"
    tmp = path.with_suffix(".tmp")
    tmp.write_text(json.dumps(data, indent=1))
    tmp.replace(path)


def wav(name, message):
    """The message's audio as WAV, padded a little either side so first and last words are not clipped."""
    rate = message["rate"]
    pad = int(PAD_SECONDS * rate)
    start, end = max(message["start"] - pad, 0), message["end"] + pad
    with open(SESSIONS / name / "audio.pcm", "rb") as fh:
        fh.seek(start * 2)
        pcm = fh.read(max(end - start, 0) * 2)
    buf = io.BytesIO()
    with wave.open(buf, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(rate)
        w.writeframes(pcm)
    return buf.getvalue()


def changes(shown, said):
    """Word-level differences between what was shown and what was said, ignoring case and punctuation as the scorers do."""
    a, b = shown.split(), said.split()
    key = lambda w: re.sub(r"[^\w'\[\]]", "", w.lower().replace("’", "'"))
    matcher = difflib.SequenceMatcher(a=[key(w) for w in a], b=[key(w) for w in b], autojunk=False)
    return [{"shown": " ".join(a[i1:i2]), "said": " ".join(b[j1:j2])}
            for op, i1, i2, j1, j2 in matcher.get_opcodes() if op != "equal"]


class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass

    def send(self, status, body, kind="application/json", headers=()):
        if isinstance(body, (dict, list)):
            body = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", kind)
        for header, value in headers:
            self.send_header(header, value)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def local(self):
        """Refuse requests addressed to any other host name, so a web page cannot reach this server by DNS rebinding."""
        port = self.server.server_address[1]
        if self.headers.get("Host") in (f"127.0.0.1:{port}", f"localhost:{port}"):
            return True
        self.send(403, {"error": "local only"})
        return False

    def session_message(self, requested, index):
        """The session's own name from the folder listing, never the request's, with the message, or (None, None)."""
        name = next((s for s in sessions() if s == requested), None)
        if name is None:
            return None, None
        return name, next((m for m in messages(name) if m["id"] == index), None)

    def do_GET(self):
        if not self.local():
            return None
        if self.path in ("/", "/index.html"):
            return self.send(200, (HERE / "index.html").read_bytes(), "text/html; charset=utf-8")
        if self.path == "/api/messages":
            out = []
            for name in sessions():
                notes = annotations(name)
                for m in messages(name):
                    out.append({**{k: v for k, v in m.items() if k != "rate"}, "session": name,
                                "seconds": round((m["end"] - m["start"]) / m["rate"], 1),
                                "annotation": notes.get(str(m["id"]))})
            return self.send(200, out)
        match = re.fullmatch(r"/api/audio/([^/]+)/(\d+)\.wav", self.path)
        if match:
            name, m = self.session_message(match[1], int(match[2]))
            return self.send_audio(wav(name, m)) if m else self.send(404, {"error": "no such message"})
        return self.send(404, {"error": "not found"})

    def send_audio(self, body):
        """Answers byte-range requests too: without them the browser cannot seek within the clip."""
        size = len(body)
        match = re.fullmatch(r"bytes=(\d*)-(\d*)", self.headers.get("Range", "").strip())
        if not match or match[1] == match[2] == "":
            return self.send(200, body, "audio/wav", [("Accept-Ranges", "bytes")])
        if match[1] == "":
            first, last = max(size - int(match[2]), 0), size - 1
        else:
            first, last = int(match[1]), min(int(match[2]) if match[2] else size - 1, size - 1)
        if first >= size or first > last:
            return self.send(416, b"", "audio/wav", [("Content-Range", f"bytes */{size}")])
        return self.send(206, body[first:last + 1], "audio/wav",
                         [("Accept-Ranges", "bytes"), ("Content-Range", f"bytes {first}-{last}/{size}")])

    def do_POST(self):
        if not self.local():
            return None
        if self.headers.get("Content-Type", "").split(";")[0] != "application/json":
            return self.send(415, {"error": "send JSON"})
        body = json.loads(self.rfile.read(int(self.headers.get("Content-Length", 0))))
        if self.path == "/api/changes":
            return self.send(200, changes(str(body.get("shown", "")), " ".join(str(body.get("said", "")).split())))
        match = re.fullmatch(r"/api/annotation/([^/]+)/(\d+)", self.path)
        if not match:
            return self.send(404, {"error": "not found"})
        name, m = self.session_message(match[1], int(match[2]))
        if not m:
            return self.send(404, {"error": "no such message"})
        status = body.get("status")
        if status not in ("right", "corrected", "skipped"):
            return self.send(400, {"error": "status must be right, corrected or skipped"})
        said = " ".join(str(body.get("said", m["text"])).split())
        found = changes(m["text"], said)
        if status != "skipped":
            status = "corrected" if found else "right"
        tags = [t if t in TAGS else None for t in body.get("tags", [])][:len(found)]
        tags += [None] * (len(found) - len(tags))
        value = {"status": status, "said": said if status != "skipped" else None,
                 "changes": found if status == "corrected" else [],
                 "tags": tags if status == "corrected" else [], "unclear": "[unclear]" in said}
        save_annotation(name, m["id"], value)
        return self.send(200, value)


def serve(args):
    if not sessions():
        print("No sessions yet. Run 'pull' with the phone connected first.", file=sys.stderr)
    server = http.server.ThreadingHTTPServer(("127.0.0.1", args.port), Handler)
    print(f"Workbench at http://127.0.0.1:{args.port} (Ctrl+C to stop)")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


def marks_in_scorer_form(levels):
    return {level: [{"start": x["start"], "end": x["end"]} for x in levels.get(level, [])] for level in LEVELS}


def export(args):
    """One row per corrected or confirmed message, in the row form tools/research-448 reads."""
    rows = []
    for name in sessions():
        notes = annotations(name)
        for m in messages(name):
            note = notes.get(str(m["id"]))
            if not note or note["status"] == "skipped" or (note["unclear"] and not args.keep_unclear):
                continue
            rows.append({"clip": f"own.{name}.{m['id']}", "set": "own", "cluster": name, "ref": note["said"],
                         "messages": [{"text": m["text"], "hypotheses": m["hypotheses"],
                                       "marks": marks_in_scorer_form(m["levels"])}],
                         "changes": note["changes"], "tags": note["tags"]})
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text("".join(json.dumps(r) + "\n" for r in rows))
    print(f"{len(rows)} messages written to {out}")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("pull").set_defaults(run=pull)
    s = commands.add_parser("serve")
    s.add_argument("--port", type=int, default=8765)
    s.set_defaults(run=serve)
    e = commands.add_parser("export")
    e.add_argument("--out", default=str(WORK / "own-rows.jsonl"))
    e.add_argument("--keep-unclear", action="store_true", help="include messages with [unclear] in them")
    e.set_defaults(run=export)
    args = parser.parse_args()
    args.run(args)


if __name__ == "__main__":
    main()
