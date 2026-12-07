<p align="center">
  <img src="assets/banner.png" alt="DD Banner" width="100%">
</p>

<p align="center">
  <img src="website/assets/app-icon.png" width="120" height="120" alt="DD Logo" style="border-radius: 24px;" />
</p>

<h1 align="center">DD — Deep Downloader</h1>

<p align="center">
  <strong>Download Smarter, Deeper.</strong>
</p>

<p align="center">
  <a href="https://github.com/SONUVERMA11/DD/releases/latest"><img src="https://img.shields.io/github/v/release/SONUVERMA11/DD?style=for-the-badge&color=00E5FF&labelColor=0A0E1A&logo=android&logoColor=white" alt="Latest Release" /></a>
  <a href="https://github.com/SONUVERMA11/DD/actions"><img src="https://img.shields.io/github/actions/workflow/status/SONUVERMA11/DD/build.yml?style=for-the-badge&color=4CAF50&labelColor=0A0E1A&logo=githubactions&logoColor=white&label=Build" alt="Build Status" /></a>
  <a href="https://github.com/SONUVERMA11/DD"><img src="https://img.shields.io/badge/Kotlin-100%25-7F52FF?style=for-the-badge&labelColor=0A0E1A&logo=kotlin&logoColor=7F52FF" alt="Kotlin" /></a>
  <a href="https://sonuverma11.github.io/DD/"><img src="https://img.shields.io/badge/Website-Live-00E5FF?style=for-the-badge&labelColor=0A0E1A&logo=googlechrome&logoColor=00E5FF" alt="Website" /></a>
</p>

<p align="center">
  <a href="https://github.com/SONUVERMA11/DD/releases/latest">📦 Download APK</a> •
  <a href="https://sonuverma11.github.io/DD/">🌐 Website</a> •
  <a href="#-features">✨ Features</a> •
  <a href="#-architecture">🏗️ Architecture</a> •
  <a href="#-screenshots">📸 Screenshots</a>
</p>

---

## 🎯 What is DD?

**DD (Deep Downloader)** is a powerful, privacy-first Android torrent search & download client built entirely in **Kotlin** with **Jetpack Compose**. It searches **11 built-in indexes (covering 40+ trackers)** plus **any Jackett / Prowlarr server (500+ more indexers)** at the same time, streams results in as each one answers, and downloads with a tuned libtorrent engine that keeps going in the background. 100% free — no paid APIs or servers.

> **⚠️ Disclaimer:** DD is a search aggregator and download manager. Users are responsible for ensuring they comply with applicable copyright laws in their jurisdiction.

---

## ✨ Features

### 🔍 Search — every index at once

| Index | How | Best for |
|-------|-----|----------|
| **Knaben** | JSON API | Meta-index of 30+ trackers (TPB, 1337x, Nyaa, EZTV, RARBG…) |
| **The Pirate Bay** | apibay JSON API | Everything |
| **YTS** | JSON API (mirrors) | HD movies with posters |
| **Torrents-CSV** | JSON API | Open DHT-scraped database |
| **Bitsearch** | HTML | DHT search engine |
| **TheRARBG** | HTML | Movies, TV, games |
| **LimeTorrents** | HTML | General |
| **Nyaa** | RSS | Anime, manga, J-music |
| **EZTV** | JSON API (mirrors) | TV episodes |
| **1337x** | HTML | General (best effort — often behind Cloudflare) |
| **Internet Archive** | JSON API | Free & public-domain books, films, music, software |
| **Torznab** | Your Jackett / Prowlarr | 500+ more indexers, all categories |

- Results **stream in** as each index answers — a slow or blocked site never holds up the rest (per-index timeout, adjustable).
- Same torrent from several indexes is **merged by info-hash** and shows "found on N sites".
- **Relevance ranking** (title match + seeders + how many sites have it), plus sort by seeds / size / date / name and filters for category, quality and minimum seeders.
- **Mirror fallback** — each index has several domains; the last one that worked is remembered.
- **Secure DNS** (DNS-over-HTTPS) gets around ISP DNS blocking; an optional **HTTP / SOCKS5 proxy** is used for both search and downloads.
- Results are cached for 20 minutes; pull **refresh** to search again.

#### Adding Jackett / Prowlarr (free, optional)

1. Install [Jackett](https://github.com/Jackett/Jackett) or [Prowlarr](https://github.com/Prowlarr/Prowlarr) on a PC, NAS, or a free-tier cloud VM, and add the indexers you want.
2. Copy the **Torznab feed URL** and **API key** (Jackett: *Copy Torznab Feed* on an indexer, or use the `all` indexer).
3. In DD: **Settings → Search indexes → Jackett / Prowlarr** → paste and tap *Add*.

---

### ⚡ Download engine

- **libtorrent** tuned for speed: up to 500 connections (adjustable), uTP + TCP, UPnP / NAT-PMP port mapping, local peer discovery, DHT with bootstrap nodes, announces to every tracker at once.
- **~100 fresh public trackers** (from ngosang/trackerslist, refreshed daily) are added to every torrent for more peers.
- **Keeps running in the background** — foreground service with live ↓/↑ speed in the notification, wake lock, and a one-tap battery-optimization exemption.
- **Survives restarts** — resume data is saved every 30 s; unfinished downloads continue after the app or phone restarts.
- **Download in order** — play a video while it downloads.
- **"Find peers"** button re-announces to all trackers and DHT when a torrent stalls.
- Open **magnet links** and **.torrent files** from any browser or file manager, or paste one in the *Add* dialog.
- Speed limits, max simultaneous downloads, Wi-Fi only, seed-after-done.
- Finished files go to `Download/DD/`, show up in Gallery / Music apps, and open with one tap.

---

### 🎨 iOS-style design, 5 themes

Large titles, inset grouped settings with coloured icon tiles, a segmented control, pills, progress rings, a frosted floating tab bar and press-scale haptic feedback on every tap. Every error is a sentence you can act on, never "null".

| Theme | Background | Accent |
|-------|-----------|--------|
| 🌙 **Midnight** | `#0B0D14` | `#0A84FF` (Blue) · `#BF5AF2` (Purple) |
| ⚫ **Pure Black** | `#000000` | White |
| ☁️ **Light** | `#F2F2F7` | `#007AFF` (Blue) |
| 🍂 **Sepia** | warm dark | Gold |
| 🌲 **Forest** | deep green | Green |

Theme follows system dark mode or can be set manually; status-bar icons flip with it.

---

### 🔒 Privacy & Security

- 🕶️ **Incognito Mode** — No search history saved
- 🌐 **Secure DNS + proxy** — encrypted DNS, optional HTTP / SOCKS5 proxy for search and peers
- 🚫 **No Analytics** — Zero tracking, zero telemetry
- 📡 **Anonymous mode** — hides client details from peers and trackers

---

### 📚 Library

- Auto-categorizes downloads: **Videos**, **Music**, **Books**, **Images**, **Archives**
- Grid and List view modes; hold a file to remove it from the list
- Real device storage bar: what DD holds vs. other apps vs. free space
- Search history with clear option
- One-tap open with the correct system app

---

## 📸 Screenshots

<p align="center">
  <img src="website/assets/search-mockup.png" width="280" alt="Search" />
  &nbsp;&nbsp;&nbsp;
  <img src="website/assets/downloads-mockup.png" width="280" alt="Downloads" />
</p>

---

## 🏗️ Architecture

```
DD/
├── core/
│   ├── data/
│   │   ├── datastore/     # DDPreferences (50+ settings)
│   │   └── db/            # Room database, DAOs, entities
│   ├── domain/model/      # TorrentResult, DownloadState, FileCategory
│   ├── ui/
│   │   ├── components/    # BottomNav, SpeedometerGauge
│   │   ├── navigation/    # Routes, NavTypes
│   │   └── theme/         # 5 color schemes, typography, shapes
│   └── util/              # FileUtils, MagnetUriBuilder
├── feature/
│   ├── search/
│   │   ├── data/          # SearchProviders (12 indexes) + streaming aggregator
│   │   └── ui/            # SearchScreen, SearchResultsScreen
│   ├── download/
│   │   └── ui/            # DownloadViewModel, ActiveDownloadsScreen
│   ├── library/
│   │   └── ui/            # LibraryScreen, LibraryViewModel
│   ├── settings/
│   │   └── ui/            # SettingsScreen, SettingsViewModel
│   └── splash/            # Animated SplashScreen
├── service/               # DownloadForegroundService
└── di/                    # Hilt modules
```

### Design Patterns

| Pattern | Usage |
|---------|-------|
| **MVVM** | ViewModels with `StateFlow` for reactive UI |
| **Repository** | Data sources abstracted behind interfaces |
| **Clean Architecture** | Separated `data → domain → presentation` layers |
| **Dependency Injection** | Hilt for compile-time DI |
| **Observer** | Compose `collectAsStateWithLifecycle()` |

### Data Flow

```
User Search → SearchViewModel → TorrentSearchAggregator (channelFlow)
                                       ↓
                       ┌───────────────┴───────────────┐
                       │ 12 SearchProviders in parallel │  ← per-index timeout,
                       │ (OkHttp + DoH + mirrors)       │    mirror fallback
                       └───────────────┬───────────────┘
                                       ↓ (each answer streams in)
                       Merge by info-hash → rank → UI updates live
                                       ↓
                              Cache in Room (20 min)
                                       ↓
                 User taps Download → resolve magnet (lazy, if needed)
                                       ↓
            DownloadManager (app-wide singleton) → TorrentEngine (libtorrent)
                                       ↓
                 ┌─────────────────────┴─────────────────────┐
                 │ Foreground service + resume data on disk  │
                 │ Save to Download/DD/ → media scan         │
                 │ Library entry + "download complete" alert │
                 └───────────────────────────────────────────┘
```

---

## 🛠️ Tech Stack

| Category | Technology |
|----------|-----------|
| **Language** | Kotlin 100% |
| **UI** | Jetpack Compose + Material 3 |
| **Architecture** | MVVM + Clean Architecture |
| **DI** | Hilt |
| **Database** | Room |
| **Preferences** | DataStore |
| **Networking** | OkHttp + Retrofit + Jsoup |
| **Async** | Kotlin Coroutines + Flow |
| **Image Loading** | Coil |
| **Typography** | Plus Jakarta Sans + DM Sans |
| **Canvas** | Custom speedometer gauge |
| **CI/CD** | GitHub Actions |
| **Min SDK** | 26 (Android 8.0) |
| **Target SDK** | 34 (Android 14) |

---

## 🚀 Getting Started

### Download

Grab the latest APK from the [**Releases**](https://github.com/SONUVERMA11/DD/releases/latest) page.

### Build from Source

```bash
# Clone
git clone https://github.com/SONUVERMA11/DD.git
cd DD

# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease

# APK location
ls app/build/outputs/apk/debug/app-debug.apk
```

### Requirements

- Android Studio Hedgehog (2023.1.1) or later
- JDK 17
- Android SDK 34

---

## 🔧 Configuration

DD offers **50+ configurable settings** via DataStore:

| Setting | Default | Description |
|---------|---------|-------------|
| Theme | Midnight Dark | 5 color schemes |
| Follow System | On | Auto dark/light mode |
| Max Concurrent Downloads | 3 | Parallel download limit |
| Wi-Fi Only | Off | Restrict to Wi-Fi |
| Auto-Save to Gallery | On | Register in MediaStore |
| Search Results Limit | 50 | Max results per query |
| Cache Duration | 30 min | Search cache lifetime |
| Incognito Mode | Off | Disable search history |
| VPN Reminder | Off | Alert if VPN inactive |
| Auto-Resume on Boot | On | Resume after restart |

---

## 📋 CI/CD Pipeline

Every push to `main` triggers two workflows:

1. **Build DD APK** — Compiles debug + release APKs, uploads as artifacts
2. **Deploy Website** — Publishes the landing page to GitHub Pages

```yaml
# Automated on every push
✓ Checkout → JDK 17 → Gradle Build → Debug APK → Release APK → Upload
```

---

## 🗺️ Roadmap

- [ ] Native LibTorrent4J integration (replace download simulation)
- [ ] FFmpeg-kit media conversion
- [ ] Proxy rotation for anti-bot protection
- [ ] Per-source enable/disable toggles for new engines
- [ ] Streaming preview before download completes
- [ ] Scheduled downloads
- [ ] Magnet URI deep link handling
- [ ] Android TV support

---

## 🤝 Contributing

Contributions are welcome! Please:

1. Fork the repository
2. Create a feature branch: `git checkout -b feature/amazing-feature`
3. Commit your changes: `git commit -m 'feat: add amazing feature'`
4. Push to branch: `git push origin feature/amazing-feature`
5. Open a Pull Request

---

## 📄 License

This project is open source. See the repository for license details.

---

## 👨‍💻 Author

**Sonu Verma**

- GitHub: [@SONUVERMA11](https://github.com/SONUVERMA11)
- Website: [sonuverma11.github.io/DD](https://sonuverma11.github.io/DD/)

---

<p align="center">
  Made with ❤️ by <strong>Sonu Verma</strong>
</p>

<p align="center">
  <a href="https://github.com/SONUVERMA11/DD/releases/latest">
    <img src="https://img.shields.io/badge/Download-Latest%20APK-00E5FF?style=for-the-badge&logo=android&logoColor=white&labelColor=0A0E1A" alt="Download" />
  </a>
</p>


---
Made with ❤️ by [Sonu Verma](https://github.com/SONUVERMA11)

