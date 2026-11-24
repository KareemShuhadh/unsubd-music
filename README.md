# UNSUBD 🫒

A simple, offline-first **Android music player** for your own files — olive `#4F5330` & bone `#EEE7D7` edition — plus a companion Python downloader that grabs songs with their **real cover art** and **synced lyrics**.

Built because the big streaming apps got too heavy. UNSUBD plays the music files on your phone, from **one folder you choose**, and nothing else. No accounts, no ads, no tracking.

<p align="center">
  <img src="docs/screenshots/library.png" width="260" alt="Library" />
  <img src="docs/screenshots/player.png" width="260" alt="Now playing" />
  <img src="docs/screenshots/lyrics.png" width="260" alt="Lyrics" />
</p>
<p align="center">
  <img src="docs/screenshots/queue.png" width="260" alt="Queue" />
  <img src="docs/screenshots/playlists.png" width="260" alt="Playlists" />
  <img src="docs/screenshots/widgets.png" width="260" alt="Home-screen widgets" />
</p>

## Features

- **Library** — songs / albums / artists + search, sorted and fast
- **You pick the music folder** — the app only ever reads that folder, so WhatsApp voice notes and recordings never show up in your library
- **Real per-song cover art** — read from each file's own embedded artwork (never the album-level guess MediaStore makes)
- **Lyrics view** — plain lyrics, or line-by-line highlight synced to playback when a synced `.lrc` exists
- **Playlists & Favorites** — create playlists, heart songs from anywhere (including the widget)
- **Queue** — reorder, remove, "up next" at a glance
- **Home-screen widgets** — two sizes (4×2 and 4×1): cover, song · artist, play/pause, skip, and a favorite button; they keep working and stay in sync even when the app is closed
- **Plays nice with the system** — ducks the music when navigation speaks, pauses for calls and when you unplug headphones, resumes afterwards (Media3 audio focus)
- **Background playback** — notification controls, sleep timer, queue survives a full restart

## Requirements

- Android **8.0+** (minSdk 26, targetSdk 35)
- To build: **Android Studio** or just a JDK 17 toolchain — Gradle wrapper included
- For the downloader: **Python 3.10+** and **ffmpeg**

## Build from source

```bash
cd app
./gradlew assembleDebug
# APK lands in app/app/build/outputs/apk/debug/
```

Or open the `app/` folder in Android Studio and press ▶.

The app is Kotlin + Jetpack Compose (Material 3) on top of **Media3 / ExoPlayer**, with a foreground `MediaSessionService` for playback. No DI framework, no database — small and readable on purpose.

## The downloader (`downloader/`)

A Python script that takes YouTube / YouTube Music links and produces properly tagged local files:

```bash
pip install yt-dlp mutagen requests     # ffmpeg also required

# one song
python music_dl.py https://youtu.be/xxxx

# a whole list, gentle mode: 2 songs then a 60s rest
python music_dl.py --file links.txt --batch 2 --cooldown 60
```

Every song comes out as:

- `Artist - Title.m4a` — the original audio stream, no re-encoding
- **Official square cover art** embedded in the file (iTunes catalogue, Deezer fallback)
- `Artist - Title.lrc` — synced lyrics when [LRCLIB](https://lrclib.net) has them

Copy the output to your phone's Music folder and UNSUBD picks everything up automatically.

> **Note:** only download content you have the rights to keep (your own uploads, free/Creative-Commons music, etc.). Respect the terms of the services you use.

### On the phone itself (`termux/`)

The same downloader runs on the phone with [Termux](https://f-droid.org/en/packages/com.termux/) (install from F-Droid, not the Play Store):

```bash
bash setup.sh                                   # one time
python music_dl.py LINK -o /sdcard/Music        # songs land straight in Music
```

## Project structure

| Folder | What it is |
|---|---|
| `app/` | The Android app — Kotlin + Jetpack Compose + Media3. Native Android, no cross-platform layer. |
| `downloader/` | The Python downloader (original-quality audio, official cover art, synced lyrics). |
| `termux/` | The same downloader prepared to run **on the phone** via Termux, with a one-time `setup.sh`. |
| `mockups/` | The original design screens the app was built from. |
| `docs/screenshots/` | Real screenshots from the running app (used above). |

## License

[MIT](LICENSE) — do whatever you want with it.
