# UNSUBD 🫒

A simple, personal Android music player for your own files — olive `#4F5330` & bone `#EEE7D7` edition — plus a companion Python downloader that grabs songs with their **real cover art** and **synced lyrics**.

Built because the big streaming apps got too heavy. UNSUBD plays the music files on your phone, from **one folder you choose**, and nothing else.

## What's in this repo

| Folder | What it is |
|---|---|
| `app/` | The Android app — Kotlin + Jetpack Compose + Media3 (ExoPlayer). Native Android, no cross-platform layer. |
| `downloader/` | Python script that downloads songs from YouTube/YouTube Music links at original quality, embeds the **official cover art** (iTunes → Deezer), and fetches **synced lyrics** (LRCLIB). Includes `links.txt` / `songs_list.md` — a personal 189-song batch list. |
| `termux/` | The same downloader prepared to run **on the phone itself** via Termux, with a one-time `setup.sh`. |
| `mockups/` | The original design screens the app was built from. |

## The app (`app/`)

- Library with songs / albums / artists + search
- **You pick the music folder** (More → Music folder) — the app never scans anything else, so WhatsApp voice notes etc. never appear
- Now Playing with real per-song cover art (read from each file's embedded art)
- Lyrics view with line-by-line highlight synced to playback
- Playlists + Favorites
- Queue, sleep timer, home-screen widgets (regular + 4×1) with heart button
- Background playback with notification controls

### Build

Open `app/` in **Android Studio** and run, or from the command line:

```bash
cd app
./gradlew assembleDebug
# APK lands in app/build/outputs/apk/debug/
```

## The downloader (`downloader/`)

```bash
cd downloader
python -m venv .venv && .venv/Scripts/activate   # Windows
pip install yt-dlp mutagen requests
# ffmpeg required (a copy lives in downloader/tools locally)

# one song
python music_dl.py https://youtu.be/xxxx

# a whole list, polite mode: 2 songs then a 60s cool-down (anti IP-block)
python music_dl.py --file links.txt --batch 2 --cooldown 60
```

Every song comes out as:
- `Artist - Title.m4a` — original audio stream, no re-encoding (YouTube Music quality)
- Official cover art embedded in the file
- `Artist - Title.lrc` — synced lyrics when LRCLIB has them

Songs land in your Music folder → UNSUBD sees them automatically.

## On the phone (`termux/`)

Inside Termux:

```bash
bash setup.sh                      # one time
python music_dl.py LINK -o /sdcard/Music
```

## Design

![now playing](mockups/1-now-playing.png)
