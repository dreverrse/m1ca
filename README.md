# m1ca

**Ultra-lightweight, ad-free, Rust-powered Android AI Browser.**

Built with **Rust Native Core (`libm1ca_core.so`) + Kotlin + Jetpack Compose** for locked **60–120fps** motion, clean Gen-Z smoked glassmorphism (`#111214`), authentic **Iconsax** icons, **Plus Jakarta Sans / JetBrains Mono / Lora** typography, and zero-telemetry privacy.

---

## Highlights (`v1.0.0`)

### Design & 60–120fps Fluid Motion
- **High Refresh Rate Lock**: automatically requests the device's highest display refresh rate (90Hz / 120Hz / 144Hz).
- **Physics-Driven Motion**: sliding active white pill inside the floating smoked-glass capsule (`Home · Explore · Agent · Library · Settings`) + GPU spring press micro-interactions.
- **Transparent Blurred Search Overlay**: tapping search floats a frosted search bar, *Paste & Go*, engine pills (**Google**, DuckDuckGo, Brave, Startpage, Qwant, Mojeek), and suggestions smoothly over the softly blurred underlying screen.
- **Firefox Desktop-Inspired Home**: centered **m1ca** lockup + search bar, 4×2 shortcuts grid, live **Weather Widget** (Open-Meteo, zero GPS permission), and live **AI Pulse** news feed.

### Breakthrough Browser & AI Features
- **Rust Native Core (`rust/m1ca-core`)**: native ARM64 & ARMv7 `.so` powering 300+ domain Ad & Tracker blocking, URL tracking parameter stripping (`utm_*`, `fbclid`, `gclid`, `si`, etc.), on-device extractive summarization, and **Anti-Clickbait & Signal-to-Noise Analysis**.
- **Split-View Dual Browser**: browse two live websites simultaneously in top & bottom panes with one-tap swap.
- **Live Element Zapper**: tap any annoying banner, overlay, or modal on a live webpage to vaporize it.
- **Live Page X-Ray**: real-time DOM scanner showing scripts, iframes, images, localStorage keys, intercepted tracker domains, Privacy Grade (`A+`), and live **Data (MB) & Load Time Saved**.
- **Bionic Speed-Reading + Local Podcast Listen (TTS)**: distraction-free Reader Mode with Bionic bolding, Lora serif / Plus Jakarta Sans toggle, and built-in offline Android TTS narration.
- **Offline Knowledge Cards**: 1-tap *Clip Card* saves title, direct answer, and 3 Rust key takeaways offline in Library.
- **Vibe Modes**: switch instantly between **Balanced**, **Study**, **Cinema**, and **Ghost**.

### Daily-Driver Essentials & Strict Privacy
- **Fullscreen HTML5 Video** (`onShowCustomView` + auto sensor landscape rotation + system bar hide) for YouTube & web video players.
- **File Upload Picker (`onShowFileChooser`)**, **Long-Press Context Menu** on links/images, **Smart External App Confirmation**, **Share Clean URL**, **Smart Web Dark Mode**, **Immersive Mode**, **Find in Page**, and **Android DownloadManager** integration.
- **Ephemeral by Default**: auto-shreds cookies, cache, WebStorage, and RAM-only history on exit or swipe from Recents + one-tap Burn button + persisted local AdBlock custom rules + Anti-Screenshot (`FLAG_SECURE`) + `WebView.MetricsOptOut`.

---

## Download

Grab the R8-optimized release APK (`m1ca-v1.0.0.apk`) directly from the [Releases](https://github.com/dreverrse/m1ca/releases) page (Android 8.0+ / minSdk 26).

## Build from Source

```bash
# 1. Test & cross-compile Rust native core (requires Android NDK)
cd rust/m1ca-core && cargo test

# 2. Run unit tests & assemble R8 release APK
gradle :app:testDebugUnitTest :app:assembleRelease
```
