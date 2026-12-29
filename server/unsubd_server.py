#!/usr/bin/env python3
"""
UNSUBD home server — streams your music folder to the UNSUBD Android app.

Run it on the machine that holds your music, next to Tailscale:

    python unsubd_server.py --dir "D:\\Music" --token pick-a-long-secret

Then in the app: More → Home server → address "100.x.y.z:8787" (your
machine's Tailscale address) → same token. Only devices inside your own
Tailscale network can even reach this port, and the token keeps everyone
else out anyway.

Endpoints (all require the token via X-UNSUBD-Token header or ?token=):
    GET /ping          -> {"ok": true, "label": ..., "songs": N}
    GET /songs         -> {"songs": [{id,title,artist,album,duration_ms,has_cover}]}
    GET /stream/<id>   -> audio bytes, supports HTTP Range (seeking)
    GET /cover/<id>    -> embedded cover image, 404 if the file has none

Needs only the Python standard library; if `mutagen` is installed
(pip install mutagen) it is used for real titles/artists/durations/covers,
otherwise titles fall back to file names.
"""

import argparse
import hashlib
import json
import os
import re
import sys
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

AUDIO_EXTS = {".mp3", ".m4a", ".flac", ".ogg", ".opus", ".aac", ".wav", ".wma"}
MIME_BY_EXT = {
    ".mp3": "audio/mpeg", ".m4a": "audio/mp4", ".aac": "audio/aac",
    ".flac": "audio/flac", ".ogg": "audio/ogg", ".opus": "audio/ogg",
    ".wav": "audio/wav", ".wma": "audio/x-ms-wma",
}
RESCAN_SECONDS = 30

try:
    import mutagen  # type: ignore
    HAVE_MUTAGEN = True
except ImportError:
    HAVE_MUTAGEN = False


def song_id(relpath: str) -> str:
    return hashlib.sha1(relpath.encode("utf-8")).hexdigest()[:16]


def meta_from_filename(relpath: str):
    name = os.path.splitext(os.path.basename(relpath))[0]
    if " - " in name:
        artist, title = name.split(" - ", 1)
        return title.strip(), artist.strip()
    return name, "Unknown artist"


def read_meta(path: str, relpath: str):
    """(title, artist, album, duration_ms, has_cover) — best effort."""
    title, artist = meta_from_filename(relpath)
    album, duration_ms, has_cover = "Unknown album", 0, False
    if HAVE_MUTAGEN:
        try:
            f = mutagen.File(path)
            if f is not None:
                def first(key):
                    v = f.get(key)
                    if not v:
                        return None
                    return str(v[0]) if isinstance(v, (list, tuple)) else str(v)
                title = first("TIT2") or first("©nam") or first("title") or title
                artist = first("TPE1") or first("©ART") or first("artist") or artist
                album = first("TALB") or first("©alb") or first("album") or album
                if getattr(f, "info", None) is not None and getattr(f.info, "length", None):
                    duration_ms = int(f.info.length * 1000)
                # any embedded picture anywhere?
                pics = getattr(f, "pictures", None)
                if pics:
                    has_cover = True
                else:
                    for key in ("covr", "APIC:", "APIC:Cover"):
                        try:
                            if key in f:
                                has_cover = True
                                break
                        except Exception:
                            pass
                    if not has_cover and getattr(f, "tags", None):
                        has_cover = any(str(k).startswith("APIC") or str(k) == "covr"
                                        for k in f.tags.keys())
        except Exception:
            pass
    return title, artist, album, duration_ms, has_cover


def extract_cover(path: str):
    """(bytes, mime) of the embedded cover, or None."""
    if not HAVE_MUTAGEN:
        return None
    try:
        f = mutagen.File(path)
        if f is None:
            return None
        # FLAC / OGG picture blocks
        pics = getattr(f, "pictures", None)
        if pics:
            data = pics[0].data
            return data, "image/png" if data[:4] == b"\x89PNG" else "image/jpeg"
        tags = getattr(f, "tags", None)
        if tags:
            # MP4 covr
            if "covr" in tags:
                data = bytes(tags["covr"][0])
                return data, "image/png" if data[:4] == b"\x89PNG" else "image/jpeg"
            # ID3 APIC frames
            for key in tags.keys():
                if str(key).startswith("APIC"):
                    frame = tags[key]
                    return bytes(frame.data), frame.mime or "image/jpeg"
    except Exception:
        return None
    return None


class Library:
    def __init__(self, root: str):
        self.root = os.path.abspath(root)
        self.entries = {}      # id -> dict
        self.last_scan = 0.0

    def scan(self, force: bool = False):
        now = time.time()
        if not force and now - self.last_scan < RESCAN_SECONDS:
            return
        self.last_scan = now
        found = {}
        for dirpath, _dirs, files in os.walk(self.root):
            for fn in files:
                ext = os.path.splitext(fn)[1].lower()
                if ext not in AUDIO_EXTS:
                    continue
                full = os.path.join(dirpath, fn)
                rel = os.path.relpath(full, self.root)
                sid = song_id(rel)
                title, artist, album, dur, has_cover = read_meta(full, rel)
                found[sid] = {
                    "id": sid,
                    "title": title,
                    "artist": artist,
                    "album": album,
                    "duration_ms": dur,
                    "has_cover": bool(has_cover),
                    "_path": full,
                    "_ext": ext,
                }
        self.entries = found

    def public_list(self):
        return [
            {k: v for k, v in e.items() if not k.startswith("_")}
            for e in sorted(self.entries.values(),
                            key=lambda e: (e["title"] or "").lower())
        ]


class Handler(BaseHTTPRequestHandler):
    server_version = "UNSUBD/1.0"

    # quieter logging: one line per request on stderr
    def log_message(self, fmt, *args):
        sys.stderr.write("[%s] %s\n" % (self.log_date_time_string(), fmt % args))

    @property
    def cfg(self):
        return self.server.cfg  # type: ignore[attr-defined]

    @property
    def lib(self):
        return self.server.lib  # type: ignore[attr-defined]

    # ------------------------------------------------------------- helpers
    def _authorized(self) -> bool:
        qs = parse_qs(urlparse(self.path).query)
        token = self.headers.get("X-UNSUBD-Token") or (qs.get("token") or [None])[0]
        return token == self.cfg["token"]

    def _send_json(self, obj, status=200):
        body = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        # tell Android's HttpURLConnection pool not to reuse the socket —
        # a pooled stale socket reads as "unexpected end of stream" forever
        self.send_header("Connection", "close")
        self.close_connection = True
        self.end_headers()
        self.wfile.write(body)

    def _deny(self):
        self._send_json({"error": "unauthorized"}, status=401)

    def _not_found(self):
        self._send_json({"error": "not found"}, status=404)

    # ------------------------------------------------------------- routes
    def do_GET(self):
        if not self._authorized():
            return self._deny()
        path = urlparse(self.path).path.rstrip("/")
        if path == "/ping":
            self.lib.scan()
            return self._send_json({
                "ok": True,
                "label": self.cfg["label"],
                "songs": len(self.lib.entries),
                "mutagen": HAVE_MUTAGEN,
            })
        if path == "/songs":
            self.lib.scan()
            return self._send_json({"songs": self.lib.public_list()})
        m = re.fullmatch(r"/stream/([0-9a-f]{16})", path)
        if m:
            return self._stream(m.group(1))
        m = re.fullmatch(r"/cover/([0-9a-f]{16})", path)
        if m:
            return self._cover(m.group(1))
        return self._not_found()

    def _stream(self, sid: str):
        self.lib.scan()
        entry = self.lib.entries.get(sid)
        if not entry:
            return self._not_found()
        full = entry["_path"]
        size = os.path.getsize(full)
        start, end = 0, size - 1
        range_header = self.headers.get("Range")
        if range_header:
            m = re.fullmatch(r"bytes=(\d*)-(\d*)", range_header.strip())
            if m:
                if m.group(1):
                    start = int(m.group(1))
                if m.group(2):
                    end = min(int(m.group(2)), size - 1)
        length = end - start + 1
        if length <= 0:
            self.send_response(416)
            self.send_header("Content-Range", f"bytes */{size}")
            self.end_headers()
            return
        self.send_response(206 if range_header else 200)
        self.send_header("Content-Type", MIME_BY_EXT.get(entry["_ext"], "application/octet-stream"))
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Content-Length", str(length))
        self.send_header("Connection", "close")
        self.close_connection = True
        if range_header:
            self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        self.end_headers()
        with open(full, "rb") as f:
            f.seek(start)
            remaining = length
            while remaining > 0:
                chunk = f.read(min(64 * 1024, remaining))
                if not chunk:
                    break
                try:
                    self.wfile.write(chunk)
                except (BrokenPipeError, ConnectionResetError):
                    break  # client (seeking player) went away — normal
                remaining -= len(chunk)

    def _cover(self, sid: str):
        self.lib.scan()
        entry = self.lib.entries.get(sid)
        if not entry:
            return self._not_found()
        cover = extract_cover(entry["_path"])
        if not cover:
            return self._not_found()
        data, mime = cover
        self.send_response(200)
        self.send_header("Content-Type", mime)
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "max-age=3600")
        self.send_header("Connection", "close")
        self.close_connection = True
        self.end_headers()
        self.wfile.write(data)


def main():
    ap = argparse.ArgumentParser(description="UNSUBD home server")
    ap.add_argument("--dir", required=True, help="folder with your music")
    ap.add_argument("--token", required=True, help="shared secret the app must send")
    ap.add_argument("--port", type=int, default=8787)
    ap.add_argument("--host", default="0.0.0.0")
    ap.add_argument("--label", default="Home server")
    args = ap.parse_args()

    if not os.path.isdir(args.dir):
        sys.exit(f"music folder not found: {args.dir}")

    lib = Library(args.dir)
    lib.scan(force=True)
    server = ThreadingHTTPServer((args.host, args.port), Handler)
    server.cfg = {"token": args.token, "label": args.label}  # type: ignore[attr-defined]
    server.lib = lib  # type: ignore[attr-defined]

    print(f"UNSUBD home server on {args.host}:{args.port}")
    print(f"  music:  {os.path.abspath(args.dir)}  ({len(lib.entries)} songs)")
    print(f"  mutagen: {'yes — real tags & covers' if HAVE_MUTAGEN else 'no — file names only (pip install mutagen)'}")
    print("  keep this window open; Ctrl+C to stop")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
