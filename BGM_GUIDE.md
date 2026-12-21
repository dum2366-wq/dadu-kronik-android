# Panduan Musik Latar (BGM) — Dadu Kronik v2.0.0

Aplikasi **Dadu Kronik v2.0.0** sudah dilengkapi sistem musik adaptif (`BgmManager.kt`) dengan *crossfade* otomatis ~900 ms, slider volume terpisah, dan pendeteksi track otomatis.

## 1. 8 Nama Track Kanonikal
Letakkan file musik (`.ogg`, `.mp3`, `.wav`, `.m4a`, atau `.flac`) di folder `assets_incoming/bgm/` dengan nama berikut:

| Nama File | Diputar Saat |
|---|---|
| `bgm_menu.*` | Layar Home & Galeri Kronik |
| `bgm_hutan_abu.*` | Bab 1 — Hutan Abu |
| `bgm_rawa_kabut.*` | Bab 2 — Rawa Kabut |
| `bgm_benteng_besi.*` | Bab 3 — Benteng Besi Retak |
| `bgm_kemah.*` | Node Kemah / Istirahat / Tempa / Pedagang |
| `bgm_battle.*` | Pertarungan biasa & mini-bos |
| `bgm_boss_final.*` | 3 variasi Bos Final Bab 4 |
| `bgm_ending.*` | Gulungan Kronik / Ending |

*(Folder `assets_incoming/bgm/` sudah di-ignore Git agar file musik besar/berlisensi tidak otomatis masuk repository publik.)*

## 2. Import & Optimasi Otomatis
Jalankan dari root proyek:
```bash
python3 tools/import_bgm.py && ./gradlew assembleRelease
```
- Jika **`ffmpeg`** terpasang: otomatis dikonversi menjadi **OGG Vorbis mono** (`-ac 1 -ar 44100 -q:a 2`, ~64–80 kbps) ke `app/src/main/res/raw/bgm_*.ogg`.
- Jika **`ffmpeg`** belum terpasang: file `.ogg`, `.mp3`, dan `.wav` langsung disalin dengan nama bersih ke `app/src/main/res/raw/`.

## 3. Verifikasi di Aplikasi
Buka menu **Pengaturan AI & Audio** di dalam aplikasi — daftar status 8 track akan otomatis menampilkan **`Terpasang`** (hijau) atau **`Belum diunggah`** (redup).
