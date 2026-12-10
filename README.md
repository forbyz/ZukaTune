<div align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_app_logo.png" width="88" alt="ZukaTune Logo" />
  <h1>ZukaTune</h1>
  <p>YouTube Music &amp; Spotify-connected music player for Android with pure artist queues, YT Music-style autoplay, drag-and-drop queue control, Story Recap, time-synced Furigana/Romaji/Indonesian lyrics, and offline playback.</p>

  <p>
    <img src="https://img.shields.io/badge/Android-v4.0.1-FF4D6D?style=flat-square&logo=android&logoColor=white" alt="Android v4.0.1" />
    <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.0.21" />
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-3DDC84?style=flat-square" alt="Min SDK 24" />
  </p>
</div>

## Download Android v4.0.1

Pick the APK that matches your device architecture (`versionCode = 9`, target SDK 35):

| Variant | Size | Notes | Download |
|---|---|---|---|
| `arm64-v8a` | 3.97 MB | Recommended for modern 64-bit Android devices | [Download APK](release/ZukaTune-v4.0.1-arm64-v8a-release.apk) |
| `armeabi-v7a` | 3.97 MB | For older 32-bit Android devices | [Download APK](release/ZukaTune-v4.0.1-armeabi-v7a-release.apk) |
| `universal` | 4.02 MB | Works across all CPU architectures | [Download APK](release/ZukaTune-v4.0.1-universal-release.apk) |

- SHA-256 checksums: [release/SHA256SUMS-v4.0.1.txt](release/SHA256SUMS-v4.0.1.txt)
- Release notes: [release/RELEASE_NOTES.md](release/RELEASE_NOTES.md)
- Signing note: Release APKs are signed with a dedicated release certificate (`CN=ZukaTune`). If you previously installed a debug-signed build (`<= v2.3.5`), uninstall it first before installing v3.0.

## Features

- **5-Tab Home Mini Slider & 4-Tab Adaptive Navigation:** The bottom bar (`Beranda`, `Favorit`, `Playlist`, `Saya` — plus `NavigationRail` on wide screens and top-right Settings gear) streamlines navigation while **Beranda** offers 5 swipeable tabs (`Beranda` with *Terakhir Diputar*, *Quick Picks*, & *Rekomendasi Hari Ini*, plus `Artis`, `Album`, `EP`, and `Playlist Komunitas` with track previews).
- **Adaptive Account Slider & Expanded 3-Category Favorites:** Switch independently per tab (`Favorit`, `Playlist`, `Saya`) along the adaptive hierarchy `YouTube Music -> Spotify -> Lokal -> Tambahkan Akun +` (`AccountSourceHierarchy`). **Favorit** spans **Lagu**, **Album**, and **Playlist**, backed by Room `MIGRATION_4_5`.
- **1-Tap Spotify Integration (No Client ID Required):** Sign in via an isolated `:login` WebView process (`SpotifyLoginActivity`), encrypt session cookies with Android Keystore (`SpotifyAccountStore` / `AndroidAuthCrypto`), sync Spotify liked tracks, saved albums, and playlists via `SpotifyAuthClient` (TOTP) + `SpotifyApiClient` (Partner GQL/REST), and resolve tracks to official `ATV` audio (`SpotifyTrackMatcher` + Room `spotify_track_map`).
- **YT Music-Style Music Recap Story & PNG Export:** Logs real active playback duration (`>= 10s` per track into `play_events`), merges Spotify top artists/tracks when linked, and renders a 5-slide Story UI (`RecapScreen`) with period filters, an isolated looping #1 soundtrack player, and `1080x1920` PNG export/share (`RecapShareExporter`).
- **Artist Queue Purity & MV / Live Filters:** `VideoContentClassifier` filters out short rhythm-game and TV-size anime clips from artist queues, separates **Videos** and **Live** carousels, resolves tracks to studio audio (`OfficialAudioResolver`), and provides `Lagu Resmi / + MV / + Live` chips in `ArtistScreen`.
- **Album/Playlist Autoplay, Flexible Queue Actions & Drag-and-Drop Reorder:** `RadioQueueEngine` supports YouTube Music-style `Putar Otomatis` after albums (`wAEB`), playlists, and artist queues; `SongActionSheet` adds *Putar Setelah Ini, Putar Berikutnya, Tambah ke Antrean, Pindahkan ke Berikutnya, Hapus + Undo,* and *Favorit*; long-press drag-and-drop (`Reorderable`) works across live Queue (`DefaultShuffleOrder`), Local Playlists (persisted Room `position`), and Albums/Online Playlists (session order).
- **Synced Lyrics, Furigana, Romaji & Translations:** Parallel 3-provider lyrics lookup with strict eligibility filtering, 5-layer `JapaneseRomajiEngine`, Indonesian batch translation, custom Kanji overrides, Sync Offset control, and 1-line `NotificationLyricsManager`.
- **YouTube Music Sync, Unified Search & Offline Cache:** Multi-client `StreamResolver` fallback, `ChunkedAudioDataSource`, Google account sync (`FEmusic_history`, Likes, Liked Albums, Playlists), unified search filters, and configurable 100 MB–5 GB offline cache inside **Saya**.

## Module Structure

| Directory | Purpose |
|---|---|
| `:core` | Shared Kotlin engine: InnerTube client/parsers, `VideoContentClassifier`, `OfficialAudioResolver`, `AccountSourceHierarchy`, `SpotifyAuthClient` / `SpotifyApiClient` / `SpotifyTrackMatcher`, `StreamResolver`, `ChunkedStreamSession`, `RadioQueueEngine`, `JapaneseRomajiEngine`, `LyricsTranslator`, and `NotificationLyricsFormatter`. |
| `:app` | Android app built with Kotlin, Jetpack Compose, Material 3, Media3 ExoPlayer, Room Database (v5), Coil, and `Reorderable`. |
| `release/` | Latest release APKs (`v4.0.1`), SHA-256 checksums, and release notes. |

## Build from Source

### Prerequisites

- JDK 17
- Android SDK with API 35 platform
- A `local.properties` file at the project root pointing to your Android SDK (`sdk.dir=C\:\\path\\to\\Android\\Sdk`)
- For signed release builds: a `keystore.properties` file at the project root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) or `ZUKATUNE_STORE_FILE` / `ZUKATUNE_STORE_PASSWORD` / `ZUKATUNE_KEY_ALIAS` / `ZUKATUNE_KEY_PASSWORD` environment variables

### Gradle Commands

Run `:core` and Android unit tests:

```powershell
.\gradlew.bat :core:test :app:testDebugUnitTest --no-daemon
```

Build signed Android release APKs (outputs to `app/build/outputs/apk/release/`):

```powershell
.\gradlew.bat :app:assembleRelease --no-daemon
```

## Author

Designed by **Forby Zuka**.
