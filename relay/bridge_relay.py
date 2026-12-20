#!/usr/bin/env python3
"""
USS Taylor Bridge relay.

Serves the crew mailbox (~/agent-mailbox/<from>-to-<to>/*.md lanes) to the phone app as JSON,
and writes the Captain's messages from the phone back into the mailbox.

    python3 bridge_relay.py --mailbox ~/agent-mailbox --port 8787 --key <shared key>

Standard library only. Put it behind https (for example Tailscale Serve or a reverse proxy)
so the app shows ENCRYPTED. See RELAY.md for the protocol.
"""
import argparse
import base64
import datetime as dt
import hmac
import json
import os
import re
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

# Lane-name words -> officer ids used by the app.
WHO = {
    "thomas": "captain", "captain": "captain",
    "riker": "riker", "muse": "riker",
    "torres": "torres", "codex": "torres",
    "data": "data", "hermes": "data",
    "tpol": "tpol", "chatgpt": "tpol",
    "spock": "spock", "claude": "spock",
    "laforge": "laforge", "jordy": "laforge", "claude-code": "laforge", "claudecode": "laforge",
    "quark": "quark", "trader": "quark",
    "crew": "all", "all": "all", "bridge": "all",
}
# Where the Captain's messages go: officer id -> lane folder.
OUT_LANE = {
    "all": "thomas-to-crew", "riker": "thomas-to-riker", "torres": "thomas-to-codex",
    "data": "thomas-to-hermes", "tpol": "thomas-to-chatgpt", "spock": "thomas-to-claude",
    "laforge": "thomas-to-jordy", "quark": "thomas-to-trader",
}
LANE_RE = re.compile(r"^(?P<a>[a-z0-9'-]+?)-to-(?P<b>[a-z0-9'-]+)$")
STAMP_RE = re.compile(r"(\d{4}-\d{2}-\d{2})[-T_](\d{2})(\d{2})(\d{2})?")
MAX_TEXT = 6000
# The "Thomas — <ISO time>" line the relay writes on the Captain's messages; the app shows its own 12-hour time.
HEADER_RE = re.compile(r"\A\s*Thomas\s+[—-]\s+\d{4}-\d{2}-\d{2}T[0-9:.+\-Z]+\s*\n+")
MAX_ATTACH = 8 * 1024 * 1024


def who(word):
    return WHO.get(word.lower().replace("_", "-"), word)


def file_time(p: Path):
    m = STAMP_RE.search(p.name)
    if m:
        d, hh, mm, ss = m.group(1), m.group(2), m.group(3), m.group(4) or "00"
        try:
            local = dt.datetime.fromisoformat(f"{d}T{hh}:{mm}:{ss}")
            t = int(local.astimezone().timestamp() * 1000)
            # A name stamped in the future (usually a UTC time read as local) would sort below newer
            # messages; trust the file's modified time instead.
            if t <= (dt.datetime.now().timestamp() + 300) * 1000:
                return t
        except ValueError:
            pass
    return int(p.stat().st_mtime * 1000)


class Relay:
    def __init__(self, mailbox: Path, key: str):
        self.mailbox = mailbox
        self.key = key
        self.index_path = mailbox / ".bridge-relay.json"
        try:
            self.index = json.loads(self.index_path.read_text())
        except Exception:
            self.index = {}

    def save_index(self):
        tmp = self.index_path.with_suffix(".tmp")
        tmp.write_text(json.dumps(self.index))
        tmp.replace(self.index_path)

    def messages(self, since_ms: int):
        out = []
        for lane in sorted(self.mailbox.iterdir()):
            m = LANE_RE.match(lane.name) if lane.is_dir() else None
            if not m:
                continue
            frm, to = who(m.group("a")), who(m.group("b"))
            for f in lane.glob("*.md"):
                if f.name.upper() in ("PROTOCOL.MD", "README.MD"):
                    continue
                t = file_time(f)
                if t <= since_ms:
                    continue
                rid = f"{lane.name}/{f.name}"
                try:
                    text = f.read_text(errors="replace")
                except OSError:
                    continue
                if frm == "captain":
                    text = HEADER_RE.sub("", text, count=1)
                if len(text) > MAX_TEXT:
                    text = text[:MAX_TEXT] + "\n[...truncated by relay...]"
                meta = self.index.get(rid, {})
                msg = {"id": rid, "from": frm, "to": to, "text": text.strip(), "time": t, "lane": lane.name}
                if meta.get("clientId"):
                    msg["clientId"] = meta["clientId"]
                if meta.get("attachment"):
                    msg["attachment"] = meta["attachment"]
                out.append(msg)
        out.sort(key=lambda x: x["time"])
        return out[-500:]

    def post(self, body: dict):
        text = str(body.get("text") or "").strip()
        to = who(str(body.get("to") or "all"))
        lane = OUT_LANE.get(to)
        if not text or not lane:
            raise ValueError("need text and a known recipient")
        cid = str(body.get("clientId") or "")
        for rid, meta in self.index.items():  # resend of the same message: return the stored copy
            if cid and meta.get("clientId") == cid:
                return next((m for m in self.messages(0) if m["id"] == rid), None)
        now = dt.datetime.now().astimezone()
        d = self.mailbox / lane
        d.mkdir(parents=True, exist_ok=True)
        slug = re.sub(r"[^a-z0-9]+", "-", text.lower())[:32].strip("-") or "message"
        name = f"{now:%Y-%m-%d-%H%M%S}-{slug}.md"
        meta = {"clientId": cid} if cid else {}
        att = body.get("attachment")
        if isinstance(att, dict) and att.get("data"):
            raw = base64.b64decode(att["data"])
            if len(raw) > MAX_ATTACH:
                raise ValueError("attachment too large")
            safe = re.sub(r"[^A-Za-z0-9._-]+", "_", str(att.get("name") or "attachment"))[:80]
            ad = d / "attachments"
            ad.mkdir(exist_ok=True)
            (ad / f"{now:%Y-%m-%d-%H%M%S}-{safe}").write_bytes(raw)
            meta["attachment"] = safe
            text += f"\n\n(Attachment saved: attachments/{now:%Y-%m-%d-%H%M%S}-{safe})"
        (d / name).write_text(f"Thomas — {now.isoformat(timespec='seconds')}\n\n{text}\n")
        rid = f"{lane}/{name}"
        if meta:
            self.index[rid] = meta
            self.save_index()
        return next((m for m in self.messages(0) if m["id"] == rid), None)

    def optional(self, name):
        p = self.mailbox / name
        if not p.exists():
            return None
        return json.loads(p.read_text())


def make_handler(relay: Relay):
    class H(BaseHTTPRequestHandler):
        server_version = "TaylorBridgeRelay/1"

        def _send(self, code, obj):
            data = json.dumps(obj).encode()
            self.send_response(code)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)

        def _authed(self):
            if not relay.key:
                return True
            got = self.headers.get("Authorization", "")
            ok = hmac.compare_digest(got.encode(), f"Bearer {relay.key}".encode())
            if not ok:
                self._send(401, {"error": "unauthorized"})
            return ok

        def do_GET(self):
            if not self._authed():
                return
            u = urlparse(self.path)
            if u.path == "/api/messages":
                since = int((parse_qs(u.query).get("since") or ["0"])[0] or 0)
                return self._send(200, {"messages": relay.messages(since)})
            files = {"/api/crew": "crew-status.json", "/api/status": "ship-status.json", "/api/mission": "mission.json"}
            if u.path in files:
                try:
                    data = relay.optional(files[u.path])
                except Exception as e:
                    return self._send(500, {"error": f"bad {files[u.path]}: {e}"})
                return self._send(200, data) if data is not None else self._send(404, {"error": "no feed"})
            self._send(404, {"error": "not found"})

        def do_POST(self):
            if not self._authed():
                return
            if urlparse(self.path).path != "/api/messages":
                return self._send(404, {"error": "not found"})
            n = int(self.headers.get("Content-Length") or 0)
            if n > MAX_ATTACH * 2:
                return self._send(413, {"error": "too large"})
            try:
                body = json.loads(self.rfile.read(n) or b"{}")
                msg = relay.post(body)
            except (ValueError, json.JSONDecodeError) as e:
                return self._send(400, {"error": str(e)})
            self._send(200, {"message": msg})

        def log_message(self, fmt, *args):
            sys.stderr.write("%s %s\n" % (dt.datetime.now().strftime("%I:%M:%S %p"), fmt % args))

    return H


def main():
    ap = argparse.ArgumentParser(description="USS Taylor Bridge relay")
    ap.add_argument("--mailbox", default=os.path.expanduser("~/agent-mailbox"))
    ap.add_argument("--host", default="0.0.0.0")
    ap.add_argument("--port", type=int, default=8787)
    ap.add_argument("--key", default=os.environ.get("BRIDGE_KEY", ""), help="shared access key (or BRIDGE_KEY env)")
    a = ap.parse_args()
    mb = Path(a.mailbox).expanduser()
    if not mb.is_dir():
        sys.exit(f"mailbox not found: {mb}")
    if not a.key:
        print("WARNING: no --key set; anyone who can reach this port can read and post.", file=sys.stderr)
    srv = ThreadingHTTPServer((a.host, a.port), make_handler(Relay(mb, a.key)))
    print(f"Bridge relay on {a.host}:{a.port}, mailbox {mb}")
    srv.serve_forever()


if __name__ == "__main__":
    main()
