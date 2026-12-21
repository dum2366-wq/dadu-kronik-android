# Dadu Kronik v2.0.0

Game petualangan *dark-fantasy* Android native (**Kotlin + XML Material 3 + ViewBinding**) dengan **4 Bab Campaign (25 node)**, **Ending Matrix 12 Ending Utama + Epilog Berlapis**, **8 Role**, **Leveling Lv 1–8 + 16 Spesialisasi**, **6 Companion**, **10 Relik & 6 Resep Tempa**, **Daily Seed Run**, **Galeri Kronik**, **Hybrid AI Dungeon Master**, dan **Musik Latar Adaptif (`BgmManager`)**.

## Struktur Data Modular (`app/src/main/assets/`)
- `roles.json` — 8 Role orisinal (5 terbuka awal + 3 unlockable).
- `skills.json` — Kurva XP Lv 1–8, 32 Skill Aktif, & 16 cabang Spesialisasi Lv 5.
- `companions.json` — 6 Calon Teman (*Raka, Mira, Sari, Gatra, Bima, Nadia*) dengan aura, assist, & konflik loyalitas.
- `items.json` — Item pakai/pasif, 10 Relik, & 6 resep Tempa Kemah.
- `chapters/chapter_1.json` s.d. `chapter_4.json` — **Hutan Abu** (6), **Rawa Kabut** (6), **Benteng Besi Retak** (6), **Kawah Mahkota Abu** (7 termasuk 3 variasi Bos Final).
- `endings.json` — 12 Ending Utama + Lapis B (Faksi/Bioma) + Lapis C (Teman & Role).

## Musik Latar Adaptif (`BgmManager.kt`)
Lihat panduan lengkap di **[BGM_GUIDE.md](BGM_GUIDE.md)**. Untuk meng-import file musik ke APK:
```bash
python3 tools/import_bgm.py && ./gradlew assembleRelease
```

## Build & Unit Test
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

## Keamanan & Hybrid AI
- `RuleEngine` lokal tetap menjadi wasit tunggal (tidak ada API key tertanam di APK).
- 3 Mode: **Lokal Offline (default, 0 token)**, **BYOK Gemini API**, **Custom Proxy HTTPS**.
- `AiPayloadValidator` men-clamp seluruh parameter AI & mem-whitelist status (`BUTA`, `TERBAKAR`, `BENTENG`, `TERLINDUNGI`, `LEMAH`, `LUMPUH`, `RACUN`, `RETAK`).
