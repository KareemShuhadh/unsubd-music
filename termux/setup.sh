#!/data/data/com.termux/files/usr/bin/bash
# UNSUBD downloader - one-time Termux setup
# Run inside Termux:  bash setup.sh
set -e

echo "==> Updating Termux packages..."
pkg update -y
pkg install -y python ffmpeg nodejs

echo "==> Installing Python tools..."
pip install --upgrade pip
pip install yt-dlp mutagen requests

echo "==> Asking for storage access (tap ALLOW on the popup)..."
termux-setup-storage

echo ""
echo "==============================================="
echo "  Setup done! From now on, to download songs:"
echo ""
echo "    cd ~"
echo "    python music_dl.py LINK [LINK...] -o /sdcard/Music"
echo ""
echo "  Example:"
echo "    python music_dl.py https://youtu.be/xxxx -o /sdcard/Music"
echo ""
echo "  Songs land straight in your Music folder with"
echo "  cover + lyrics - open UNSUBD and they are there."
echo "  Long lists are safe: 2 songs, then a 60s rest."
echo "==============================================="
