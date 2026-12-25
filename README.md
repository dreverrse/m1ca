# Veil Browser

Browser Android native yang **sangat amat ringan**, **bebas iklan**, dan **mengutamakan privasi total**.

Dibangun menggunakan Kotlin + Android System WebView bawaan perangkat (tanpa *bundle* engine browser besar dan tanpa library telemetri pihak ketiga), sehingga ukuran APK sangat kecil (~1–2 MB), hemat RAM, dan langsung terbuka seketika.

## Fitur Utama

### 1. Ad & Tracker Blocker Bawaan (`AdBlockEngine`, `CosmeticFilter`, `UrlSanitizer`)
- **Blokir level jaringan (`shouldInterceptRequest`)**: ratusan domain jaringan iklan, pelacak analitik, *session replay*, *pop-under*, dan *cryptominer* (global & regional Indonesia) diblokir **sebelum menyentuh jaringan**.
- **Tracking Parameter Stripper**: otomatis membersihkan parameter pelacak pada URL (`utm_*`, `fbclid`, `gclid`, `ttclid`, `igshid`, `si`, dll.) tanpa merusak tautan (seperti timestamp `?t=` YouTube).
- **Cosmetic Ad Hiding**: menyembunyikan ruang iklan kosong dan *sticky banner* lewat injeksi CSS ringan.

### 2. Mode Ephemeral / Auto-Hapus Total (`PrivacyCleaner`, `SessionCleanupService`)
- **Auto-hapus saat ditutup**: setiap kali aplikasi keluar atau di-*swipe* dari *Recents*, seluruh cookie, cache, riwayat, IndexedDB, LocalStorage, form data, kredensial HTTP, dan file `app_webview` dihapus total.
- **Tombol Burn (🔥)**: satu ketukan untuk menghancurkan semua tab dan menghapus seluruh sesi seketika.
- **Opsi Auto-Hapus saat ke Background**: bisa diaktifkan dari Perisai Privasi.
- **Anti-Screenshot & Hide in Recents** (`FLAG_SECURE`): aktif secara bawaan agar layar tidak tertangkap di App Switcher.
- **No-Personalized-Learning Keyboard**: memberi tahu keyboard Android untuk tidak mempelajari/merekam URL atau pencarian yang diketik.

### 3. HTTPS-Only Mode & WebView Hardening (`WebViewHardener`, `VeilWebViewClient`)
- **HTTPS-Only**: otomatis meningkatkan koneksi `http://` ke `https://` dan memblokir *subresource* HTTP tidak aman (`MIXED_CONTENT_NEVER_ALLOW`). Jika situs tidak mendukung HTTPS, muncul halaman peringatan dengan pilihan eksplisit *allow once* (hanya di RAM sesi ini).
- **Validasi SSL ketat**: tidak pernah meloloskan sertifikat SSL yang tidak valid.
- **Blokir Third-Party Cookies, Pop-up, & Autoplay** secara bawaan.
- **Zero File/Geolocation/Camera/Mic leak**: akses `file://`, `content://`, geolokasi, kamera, dan mikrofon diblokir total; izin manifest hanya `INTERNET` & `ACCESS_NETWORK_STATE`.
- **Opt-out Telemetri WebView**: `WebView.MetricsOptOut = true`, `allowBackup = false`, dan menghapus header `X-Requested-With` agar identitas aplikasi tidak bocor ke situs web.

### 4. Anti-Fingerprinting & User-Agent Generik (`AntiFingerprint`)
- Menggunakan **Reduced Generic Chrome Mobile UA** (`Linux; Android 10; K`) agar model HP, merek, dan *build ID* tidak terbaca situs.
- Injeksi skrip anti-fingerprinting pada *document-start*: mengirim `DNT: 1` & `Sec-GPC: 1`, menormalkan `hardwareConcurrency` & `deviceMemory`, menonaktifkan `getBattery()` & `sendBeacon()`, **memblokir kebocoran IP WebRTC**, serta menyamarkan sidik jari Canvas & WebGL per sesi.
- Tersedia toggle **Matikan JavaScript** untuk mode baca super ringan dan keamanan maksimum.

### 5. Fungsionalitas Browser Esensial
- **Multi-Tab Manager**: buat, pindah, dan tutup tab terisolasi dengan mudah.
- **Bookmark Lokal** (`filesDir/bookmarks.json`): tersimpan murni di perangkat, tanpa akun/cloud/backup.
- **Find in Page**: cari teks di halaman lengkap dengan jumlah kecocokan dan navigasi atas/bawah.
- **Pilihan Mesin Pencari Privat**: DuckDuckGo (default), Startpage, Brave Search, Qwant, Mojeek.

## Cara Build APK

### Opsi 1: Android Studio / Gradle Lokal (JDK 17 + Android SDK 34)
```bash
cd /root/veil-browser
gradle :app:testDebugUnitTest :app:assembleDebug
```
File APK hasil build akan berada di:
`app/build/outputs/apk/debug/app-debug.apk`

Untuk build rilis super kecil (dengan R8 minification & resource shrinking):
```bash
gradle :app:assembleRelease
```

### Opsi 2: Build Otomatis via GitHub Actions
Proyek ini sudah menyertakan `.github/workflows/android.yml`. Cukup push ke repositori GitHub, lalu unduh artefak `veil-browser-debug-apk` dari tab **Actions**.
