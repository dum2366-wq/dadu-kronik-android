#!/usr/bin/env python3
"""Import and optimize BGM files from assets_incoming/bgm/ into app/src/main/res/raw/."""
import os
import re
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
INCOMING_DIR = os.path.join(ROOT, "assets_incoming", "bgm")
RAW_DIR = os.path.join(ROOT, "app", "src", "main", "res", "raw")

CANONICAL_TRACKS = [
    "bgm_menu",
    "bgm_hutan_abu",
    "bgm_rawa_kabut",
    "bgm_benteng_besi",
    "bgm_kemah",
    "bgm_battle",
    "bgm_boss_final",
    "bgm_ending",
]
SUPPORTED_EXTS = {".mp3", ".wav", ".ogg", ".m4a", ".flac"}


def match_track(filename: str) -> str | None:
    stem = os.path.splitext(filename)[0].lower()
    stem = re.sub(r"[^a-z0-9_]+", "_", stem).strip("_")
    for track in CANONICAL_TRACKS:
        if stem == track or stem.startswith(track + "_") or stem.startswith(track):
            return track
    return None


def main() -> int:
    os.makedirs(INCOMING_DIR, exist_ok=True)
    os.makedirs(RAW_DIR, exist_ok=True)
    has_ffmpeg = shutil.which("ffmpeg") is not None
    print(f"ffmpeg tersedia: {'YA' if has_ffmpeg else 'TIDAK (mode salin langsung)'}")

    files = sorted(
        f for f in os.listdir(INCOMING_DIR)
        if os.path.splitext(f)[1].lower() in SUPPORTED_EXTS
    )
    if not files:
        print(f"Tidak ada file audio di {INCOMING_DIR}.")
        print("Track yang didukung:", ", ".join(CANONICAL_TRACKS))
        return 0

    imported = 0
    for fname in files:
        track = match_track(fname)
        if not track:
            print(f"[SKIP] {fname} tidak cocok dengan 8 nama track kanonikal.")
            continue
        src = os.path.join(INCOMING_DIR, fname)
        ext = os.path.splitext(fname)[1].lower()

        # Remove old version of the same track before importing
        for old_ext in (".ogg", ".mp3", ".wav"):
            old_path = os.path.join(RAW_DIR, f"{track}{old_ext}")
            if os.path.exists(old_path):
                os.remove(old_path)

        if has_ffmpeg:
            dst = os.path.join(RAW_DIR, f"{track}.ogg")
            cmd = [
                "ffmpeg", "-y", "-i", src,
                "-ac", "1", "-ar", "44100",
                "-c:a", "libvorbis", "-q:a", "2",
                dst,
            ]
            subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            size_kb = os.path.getsize(dst) // 1024
            print(f"[OK][OGG] {fname} -> res/raw/{track}.ogg ({size_kb} KB)")
            imported += 1
        elif ext in {".ogg", ".mp3", ".wav"}:
            dst = os.path.join(RAW_DIR, f"{track}{ext}")
            shutil.copy2(src, dst)
            size_kb = os.path.getsize(dst) // 1024
            warn = " (PERINGATAN: file besar, pertimbangkan pasang ffmpeg untuk konversi OGG)" if size_kb > 2500 else ""
            print(f"[OK][COPY] {fname} -> res/raw/{track}{ext} ({size_kb} KB){warn}")
            imported += 1
        else:
            print(f"[SKIP] {fname} ({ext}) butuh ffmpeg untuk konversi ke Android OGG.")

    print(f"Selesai. {imported} track berhasil di-import.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
