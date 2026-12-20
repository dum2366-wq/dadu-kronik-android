# Dadu Kronik

Game petualangan *dark-fantasy* berbasis node, kartu, dan dadu **d20** untuk Android native (**Kotlin + XML Material 3 + ViewBinding**). Seluruh nama, dunia, musuh, dan lore 100% orisinal dalam **Bahasa Indonesia**.

## Fitur Utama (v1.0.0)
- **3 Kelas Awal**: *Pejuang* (TNG +3, mitigasi fisik), *Pemburu* (KLC +3, bonus aksi pembuka tempur), dan *Cendekia* (CRD +3, bonus +1 saat reroll).
- **Aturan Dadu d20 Inti**: `Total = d20 + bonusStat + bonusItem + bonusSituasional` vs `DC`, lengkap dengan **Natural 20** (Kritis), **Natural 1** (Gagal Kritis + screen shake & flash merah), serta **Reroll 1 Fokus**.
- **6 Node Bercabang**: *Gerbang Hutan Abu* → *Bandit Rimba / Jembatan Reruntuhan* → *Kemah Pengembara* → *Penjaga Makam Batu / Roh Penunggu Sumur* → *Altar Bara* → Bos **Raksasa Abu** (2 fase + telegraph serangan).
- **Tas 3 Slot & Emas**: item pakai (*Perban Kasar*, *Ramuan Penyembuh*, *Bubuk Asap*, *Bom Bara*) dan item pasif (*Jimat Besi*, *Lentera Kuno*, *Belati Tajam*).
- **Auto-Save Lokal**: progres otomatis tersimpan di `SharedPreferences` JSON.
- **Aset Visual & Audio Orisinal**: 10 ilustrasi 4:3 bergaya *hand-inked parchment* (WebP di `drawable-nodpi`), adaptive icon d20 emas-crimson, ikon kelas/stat VectorDrawable, dan 7 SFX `.wav` ter-sintesis (`tools/generate_sfx.py`).

## Arsitektur Hybrid AI (Hemat Token & Aman)
Mesin aturan Kotlin lokal (`RuleEngine`) selalu menjadi **wasit tunggal**. AI tidak pernah mengubah HP, Emas, atau Inventaris secara langsung.

| Mode | Kebutuhan | Keterangan |
|---|---|---|
| **Lokal Offline** *(default)* | 0 token, tanpa internet | `FreeActionLocalParser` berbasis kamus intent Bahasa Indonesia |
| **BYOK Gemini API** | API key milik pengguna | Disimpan lokal di perangkat; model default `gemini-2.5-flash` (bisa diubah) |
| **Custom Proxy HTTPS** | URL proxy HTTPS + bearer token opsional | Wajib `https://` (`usesCleartextTraffic="false"`) |

Seluruh respons JSON AI wajib lolos `AiPayloadValidator` (anti-cheat clamping: `dc` 8..18, `damage_enemy` 0..6 / maks 5 ke Bos, `heal_player` 0..4, `gold_delta` -10..15, whitelist stat & status). Timeout 8 detik atau JSON invalid otomatis fallback ke parser lokal.

## Build & Unit Test
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

### Konfigurasi Release Signing (Aman)
Jangan pernah commit keystore ke repository. Simpan di `keystore/release.jks` dan isi `keystore.properties` (keduanya sudah di-`.gitignore`) atau set environment variables:
- `KEYSTORE_PATH`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

## Instalasi APK
Unduh `DaduKronik-v1.0.0-release.apk` dari halaman **GitHub Releases**, aktifkan izin instalasi dari sumber tidak dikenal pada perangkat Android (Android 8.0+ / `minSdk 26`), lalu pasang APK.
