# -*- coding: utf-8 -*-
"""
UNSUBD music downloader
========================
Paste a link (YouTube / YouTube Music) and this script will:

  1. Download the ORIGINAL audio stream (m4a/AAC preferred - the same
     quality YouTube Music gives you, ~128-160 kbps, no re-encoding).
  2. Embed the OFFICIAL square release artwork (iTunes/Deezer catalogues,
     the same cover YouTube Music shows); falls back to the video
     thumbnail when the song exists nowhere else.
  3. Write clean title / artist tags (video noise like
     "(Official Video)" is stripped; LRCLIB's canonical names win).
  4. Try to fetch lyrics from LRCLIB and save them next to the song
     (synced .lrc when available, plain text otherwise).

Batch safety: by default it downloads 2 songs, then rests 60 seconds
(--batch / --cooldown) so a long list does not look like a bot attack.

The song always comes first: if cover or lyrics fail, the download
still succeeds - you just get a note about what is missing.

Usage
-----
    python music_dl.py <link> [more links...]
    python music_dl.py --file links.txt
    python music_dl.py <link> -o D:\\Music
    python music_dl.py --file links.txt --batch 3 --cooldown 90

Then copy the output folder to your phone's Music folder - UNSUBD will
pick everything up automatically (cover + lyrics included).
"""
import argparse
import json
import re
import shutil
import subprocess
import sys
import time
import unicodedata
from pathlib import Path

try:
    import requests
except ImportError:
    requests = None

try:
    from mutagen.mp4 import MP4, MP4Cover
except ImportError:
    MP4 = None


# ---------------------------------------------------------------- helpers
NOISE = re.compile(
    r"[\(\[][^\)\]]*(official|video|audio|lyric|lyrics|mv|hd|hq|4k|"
    r"visualizer|visualiser|music video|lyric video)[^\)\]]*[\)\]]",
    re.IGNORECASE,
)


def clean_name(s: str) -> str:
    """Make a safe file name, keep it readable."""
    s = unicodedata.normalize("NFKC", s)
    s = re.sub(r'[\\/:*?"<>|]', "", s)
    return s.strip().strip(".") or "song"


def clean_title(t: str) -> str:
    t = unicodedata.normalize("NFKC", t).replace("\ufeff", "")
    t = NOISE.sub("", t)
    t = re.sub(r"(?:\s*#\S+)+", "", t)  # hashtags copied from video titles
    return re.sub(r"\s{2,}", " ", t).strip(" -–")


def base_artist(a: str) -> str:
    """'Adonis | ادونيس' -> 'Adonis'"""
    return re.split(r"[|/•]", a)[0].strip()


def latin_prefix(s: str) -> str:
    m = re.match(r"^[\x20-\x7E’'&]+", s)
    return (m.group(0).strip() if m else "")


def title_candidates(meta: dict, artist: str) -> list[str]:
    raw = clean_title(meta.get("track") or meta.get("title") or "")
    cands = [meta.get("track") or "", raw]
    # strip "<artist> - " prefix when present
    if artist and raw.lower().startswith(artist.lower() + " -"):
        raw2 = raw[len(artist) + 3:]
        cands.append(raw2)
        cands.append(raw2.split(" - ")[0])
    if " - " in raw:
        cands.append(raw.split(" - ", 1)[1])
        cands.append(raw.split(" - ", 1)[1].split(" - ")[0])
    lp = latin_prefix(cands[-1] if cands else "")
    if lp:
        cands.append(lp)
    seen, out = set(), []
    for c in cands:
        c = c.strip()
        if c and c.lower() not in seen:
            seen.add(c.lower())
            out.append(c)
    return out


def find_ffmpeg_dir() -> str | None:
    """Prefer the bundled copy in ./tools, then imageio-ffmpeg, then PATH."""
    here = Path(__file__).parent / "tools"
    if (here / "ffmpeg.exe").exists() or (here / "ffmpeg").exists():
        return str(here)
    try:
        import imageio_ffmpeg
        return str(Path(imageio_ffmpeg.get_ffmpeg_exe()).parent)
    except Exception:
        pass
    exe = shutil.which("ffmpeg")
    return str(Path(exe).parent) if exe else None


def find_js_runtime() -> str | None:
    return "node" if shutil.which("node") else None


def run_ytdlp(link: str, out_dir: Path) -> Path:
    """Download best original audio + thumbnail; return audio path."""
    out_tmpl = str(out_dir / "%(title)s.%(ext)s")
    cmd = [
        sys.executable, "-m", "yt_dlp",
        "-f", "bestaudio[ext=m4a]/bestaudio",
        "--no-playlist",
        "--write-thumbnail",
        "--convert-thumbnails", "jpg",
        "-o", out_tmpl,
        "--print", "after_move:filepath",
    ]
    ffmpeg_dir = find_ffmpeg_dir()
    if ffmpeg_dir:
        cmd += ["--ffmpeg-location", ffmpeg_dir]
    js = find_js_runtime()
    if js:
        cmd += ["--js-runtimes", js]
    cmd.append(link)
    proc = subprocess.run(cmd, capture_output=True, text=True,
                          encoding="utf-8", errors="replace")
    if proc.returncode != 0:
        raise RuntimeError(f"yt-dlp failed for {link}:\n{proc.stderr[-800:]}")
    audio_path = Path(proc.stdout.strip().splitlines()[-1])
    if not audio_path.exists():
        cands = sorted(out_dir.glob("*.*"), key=lambda p: p.stat().st_mtime)
        audio_path = [p for p in cands if p.suffix.lower() in
                      (".m4a", ".mp3", ".opus", ".ogg", ".webm")][-1]
    return audio_path


def get_metadata(link: str) -> dict:
    cmd = [sys.executable, "-m", "yt_dlp", "--dump-single-json",
           "--no-playlist", "--skip-download"]
    js = find_js_runtime()
    if js:
        cmd += ["--js-runtimes", js]
    cmd.append(link)
    proc = subprocess.run(cmd, capture_output=True, text=True,
                          encoding="utf-8", errors="replace")
    if proc.returncode != 0:
        return {}
    try:
        return json.loads(proc.stdout)
    except json.JSONDecodeError:
        return {}


# ---------------------------------------------------------------- cover + tags
def fetch_official_cover(titles: list[str], artist: str) -> bytes | None:
    """Try to get the official square release artwork (the one YouTube
    Music / Spotify show) from free public catalogues: iTunes, then
    Deezer. Returns image bytes or None."""
    if requests is None:
        return None
    headers = {"User-Agent": "UNSUBD-dl/1.0"}
    queries = []
    for t in titles:
        q = f"{t} {artist}".strip()
        if q and q.lower() not in [x.lower() for x in queries]:
            queries.append(q)
    if artist:
        queries.append(artist)

    def artist_ok(hit_artist: str) -> bool:
        if not artist:
            return True
        a, h = artist.lower(), hit_artist.lower()
        return a in h or h in a

    # 1) iTunes Search API - artworkUrl100 can be rewritten to 1200px
    for q in queries:
        try:
            r = requests.get(
                "https://itunes.apple.com/search",
                params={"term": q, "media": "music", "entity": "song",
                        "limit": 10},
                headers=headers, timeout=15,
            )
            if r.status_code != 200:
                continue
            hits = r.json().get("results", [])
            hits.sort(key=lambda h: not artist_ok(h.get("artistName", "")))
            for h in hits:
                url = h.get("artworkUrl100")
                if not url:
                    continue
                big = re.sub(r"\d+x\d+bb", "1200x1200bb", url)
                img = requests.get(big, headers=headers, timeout=20)
                if img.status_code == 200 and len(img.content) > 10_000:
                    return img.content
        except requests.RequestException:
            continue

    # 2) Deezer - cover_xl is 1000x1000
    for q in queries:
        try:
            r = requests.get("https://api.deezer.com/search",
                             params={"q": q}, headers=headers, timeout=15)
            if r.status_code != 200:
                continue
            hits = r.json().get("data", [])
            hits.sort(key=lambda h: not artist_ok(
                (h.get("artist") or {}).get("name", "")))
            for h in hits:
                url = (h.get("album") or {}).get("cover_xl")
                if not url:
                    continue
                img = requests.get(url, headers=headers, timeout=20)
                if img.status_code == 200 and len(img.content) > 10_000:
                    return img.content
        except requests.RequestException:
            continue
    return None


def embed_cover_and_tags(audio: Path, title: str, artist: str, album: str,
                         cover: bytes | None):
    if MP4 is None or audio.suffix.lower() != ".m4a":
        return "skipped (only m4a supported for embedding)"
    tags = MP4(str(audio))
    tags["\xa9nam"] = [title]
    if artist:
        tags["\xa9ART"] = [artist]
    if album:
        tags["\xa9alb"] = [album]
    if cover:
        fmt = (MP4Cover.FORMAT_PNG if cover[:4] == b"\x89PNG"
               else MP4Cover.FORMAT_JPEG)
        tags["covr"] = [MP4Cover(cover, imageformat=fmt)]
    tags.save()
    return "embedded"


def find_thumbnail(audio: Path) -> Path | None:
    for cand in audio.parent.glob(audio.stem + ".*"):
        if cand.suffix.lower() in (".jpg", ".jpeg", ".webp", ".png"):
            return cand
    return None


# ---------------------------------------------------------------- lyrics
def fetch_lyrics(titles: list[str], artist: str,
                 duration: float | None) -> dict | None:
    """Query LRCLIB with progressively simpler titles.
    Returns {text, synced, track, artist} or None."""
    if requests is None:
        return None
    base = "https://lrclib.net"
    headers = {"User-Agent": "UNSUBD-dl/1.0"}

    def pack(d: dict) -> dict | None:
        text = d.get("syncedLyrics") or d.get("plainLyrics")
        if not text:
            return None
        return {
            "text": text,
            "synced": bool(d.get("syncedLyrics")),
            # LRCLIB names are usually canonical, but some entries carry
            # the same junk as video titles - clean before trusting
            "track": clean_title(d.get("trackName") or ""),
            "artist": clean_title(d.get("artistName") or ""),
        }

    try:
        for title in titles:
            params = {"track_name": title}
            if artist:
                params["artist_name"] = artist
            attempts = [dict(params)]
            if duration:
                attempts.insert(0, dict(params, duration=int(duration)))
            for p in attempts:
                r = requests.get(base + "/api/get", params=p,
                                 headers=headers, timeout=15)
                if r.status_code == 200:
                    hit = pack(r.json())
                    if hit:
                        return hit
        # search fallbacks: structured first, then free-text; all titles
        for title in titles:
            queries = []
            if artist:
                queries.append({"track_name": title, "artist_name": artist})
            queries.append({"track_name": title})
            queries.append({"q": f"{title} {artist}".strip()})
            for params in queries:
                r = requests.get(base + "/api/search", params=params,
                                 headers=headers, timeout=15)
                if r.status_code != 200:
                    continue
                hits = r.json()
                for want_synced in (True, False):
                    for h in hits:
                        if bool(h.get("syncedLyrics")) == want_synced:
                            packed = pack(h)
                            if packed:
                                return packed
    except requests.RequestException:
        pass
    return None


# ---------------------------------------------------------------- main
def process(link: str, out_dir: Path) -> dict:
    result = {"link": link, "song": None, "cover": "missing",
              "lyrics": "not found", "ok": False}
    meta = get_metadata(link)
    artist = base_artist(
        meta.get("artist") or meta.get("creator") or meta.get("uploader") or "")
    duration = meta.get("duration")

    audio = run_ytdlp(link, out_dir)
    target = audio.with_name(clean_name(audio.stem) + audio.suffix)
    if target != audio and not target.exists():
        audio.rename(target)
        audio = target

    # lyrics first - LRCLIB's canonical names also clean up our tags
    lyr = fetch_lyrics(title_candidates(meta, artist), artist, duration)

    title = (lyr or {}).get("track") or clean_title(
        meta.get("track") or meta.get("title") or audio.stem)
    final_artist = (lyr or {}).get("artist") or artist
    # some sources return 'Artist - Title' as the track name - drop the echo
    if final_artist:
        title = re.sub(rf"^{re.escape(final_artist)}\s*[-–]\s*", "",
                       title, flags=re.IGNORECASE)
    album = meta.get("album") or ""

    # rename to clean "Artist - Title" when we have both
    thumb = find_thumbnail(audio)  # grab it before any rename breaks the pairing
    if final_artist and title:
        nice = audio.with_name(clean_name(f"{final_artist} - {title}") + audio.suffix)
        if nice != audio and not nice.exists():
            audio.rename(nice)
            audio = nice
    result["song"] = audio.name

    # cover: official release art first, YouTube thumbnail as fallback
    cover = fetch_official_cover(title_candidates(meta, final_artist),
                                 final_artist)
    source = "official art"
    if cover is None:
        cover = thumb.read_bytes() if thumb and thumb.exists() else None
        source = "youtube thumbnail"
    msg = embed_cover_and_tags(audio, title, final_artist, album, cover)
    result["cover"] = (f"embedded ({source})" if msg == "embedded"
                       else f"no cover ({msg})")
    if thumb and thumb.exists():
        thumb.unlink()  # art is inside the file now

    if lyr:
        lrc_path = audio.with_suffix(".lrc")
        lrc_path.write_text(lyr["text"], encoding="utf-8")
        kind = "synced" if lyr["synced"] else "plain"
        result["lyrics"] = f"{kind} ({lrc_path.name})"

    result["ok"] = True
    return result


def main():
    ap = argparse.ArgumentParser(description="UNSUBD music downloader")
    ap.add_argument("links", nargs="*", help="one or more video/song links")
    ap.add_argument("--file", help="text file with one link per line")
    ap.add_argument("-o", "--out", default="downloads",
                    help="output folder (default: ./downloads)")
    ap.add_argument("--batch", type=int, default=2,
                    help="download this many songs, then rest (default: 2)")
    ap.add_argument("--cooldown", type=int, default=60,
                    help="rest seconds between batches (default: 60)")
    args = ap.parse_args()

    links = list(args.links)
    if args.file:
        links += [ln.strip() for ln in Path(args.file).read_text(
            encoding="utf-8").splitlines() if ln.strip()]
    if not links:
        ap.error("give me at least one link (or --file links.txt)")

    out_dir = Path(args.out).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)

    print(f"Downloading {len(links)} item(s) -> {out_dir}")
    if len(links) > args.batch:
        print(f"(batch mode: {args.batch} songs, then {args.cooldown}s rest)\n")
    else:
        print()
    for i, link in enumerate(links, 1):
        if i > 1 and (i - 1) % args.batch == 0:
            print(f"-- cooldown: resting {args.cooldown}s "
                  f"to keep YouTube friendly --")
            for left in range(args.cooldown, 0, -10):
                print(f"   {left}s...", end="\r")
                time.sleep(min(10, left))
            print("   back to work      ")
        print(f"[{i}/{len(links)}] {link}")
        try:
            res = process(link, out_dir)
            print(f"    song   : {res['song']}")
            print(f"    cover  : {res['cover']}")
            print(f"    lyrics : {res['lyrics']}")
        except Exception as exc:  # keep going with the next link
            print(f"    FAILED : {exc}")
        print()
    print("Done. Copy the folder to your phone's Music directory and enjoy.")


if __name__ == "__main__":
    main()
