# ZukaTune v3.0 - Release Notes (Android)

**Package:** `com.zukatune.app`
**Version:** `3.0` (`versionCode = 9`)
**Min / Target SDK:** Android 7.0 (API 24) / Android 15 (API 35)

## Yang Baru di v3.0

- **Kemurnian Antrean Artis & Filter MV / Live (`Batch A`):** `VideoContentClassifier` dan `OfficialAudioResolver` memfilter klip game ritmik / anime pendek (*TV-size*) dari antrean artis agar otomatis memprioritaskan trek studio resmi (`ATV`), memisahkan carousel **Video** dan **Live**, memuat `allSongsBrowseId`, serta menambahkan filter chip `Lagu Resmi / + MV / + Live` pada `ArtistScreen`.
- **Putar Otomatis ala YouTube Music, Aksi Antrean Fleksibel & Drag-and-Drop (`Batch B`):** Dukungan `QueueMode.ALBUM` (`params = "wAEB"` + afinitas artis dan genre) dengan toggle **Putar Otomatis** (`RadioQueueEngine` & `PlaybackService`), menu `SongActionSheet` (*Putar Setelah Ini, Putar Berikutnya, Tambah ke Antrean, Pindahkan ke Berikutnya, Hapus dari Antrean + Undo, Hapus dari Playlist, Favorit*), serta reorder drag-and-drop (`sh.calvin.reorderable:2.4.3`) di Antrean (`DefaultShuffleOrder`), Playlist Lokal (Room `position`), maupun Album/Playlist Online (sesi pemutaran).
- **Beranda 5 Mini-Tab Slider, 4 Tab Navigasi (`Saya`), Pengaturan & Favorit Diperluas (`Batch C`):** Navigasi bawah disederhanakan menjadi 4 tab (`Beranda`, `Favorit`, `Playlist`, `Saya`) dengan tombol **Pengaturan** tetap di pojok kanan atas; **Beranda** menghadirkan 5 mini-tab slider (`Beranda` *Terakhir Diputar + Quick Picks + Rekomendasi Hari Ini*, `Artis`, `Album`, `EP`, `Playlist Komunitas` lengkap dengan pratinjau lagu); `AccountSourceSlider` adaptif (`YouTube Music -> Spotify -> Lokal -> Tambahkan Akun +`) bekerja independen di tiap tab, dan **Favorit** mendukung kategori **Lagu**, **Album**, dan **Playlist** (migrasi Room `MIGRATION_4_5` versi DB `5`).
- **Integrasi Spotify 1-Ketuk (Tanpa Client ID) & Layar Story Recap (`Batch D`):** `SpotifyLoginActivity` terisolasi di `android:process=":login"` dengan penyimpanan terenkripsi `AndroidAuthCrypto` (`SpotifyAccountStore`), klien token TOTP + Spotify Partner GQL/REST clean-room (`SpotifyAuthClient`, `SpotifyHashStore`, `SpotifyApiClient`), serta pencocokan lagu Dice bigram ke `ATV` (`SpotifyTrackMatcher` + cache Room `spotify_track_map`). Pelacakan waktu putar aktif nyata (`>= 10 detik` -> `RecapDao`) ditampilkan di Story UI 5 slide (`RecapScreen`) lengkap dengan soundtrack `ExoPlayer` terisolasi dan ekspor/bagikan PNG 1080×1920 (`RecapShareExporter`).

## Verifikasi Build & Pengujian v3.0

- **Unit Test Offline Android & Core (`.\gradlew :core:test :app:testDebugUnitTest --no-daemon`):** **114/114** unit test aktif di **21** suite XML (`AccountSourceHierarchyTest`, `SpotifyTrackMatcherTest`, `InnerTubeParsersTest`, `AppDatabaseMigrationTest`, `RadioQueueEngineTest`, dll.) lulus, `0` failure, `0` error (`1` live test dilewati tanpa `-DrunLiveTests=true`).
- **Release Build (`.\gradlew :app:assembleRelease --no-daemon`):** R8 minification (`isMinifyEnabled = true`, `isShrinkResources = true`), `lintVitalRelease`, serta penandatanganan rilis selesai bersih (`BUILD SUCCESSFUL`).

## Artefak Rilis v3.0

Checksums: `SHA256SUMS-v3.0.txt`

| File | Ukuran | SHA-256 |
|---|---|---|
| ZukaTune-v3.0-arm64-v8a-release.apk | 3894885 | 9e70ef5d5c8f5c79adf9632e5f9f6d24e138d2603a1a84f15cefe55d38dd2a28 |
| ZukaTune-v3.0-armeabi-v7a-release.apk | 3892043 | 9bbeb449e33173fdf200840aa9577ba19e31c1184932599905d0cd9a924c09a2 |
| ZukaTune-v3.0-universal-release.apk | 3944958 | 44d808b03449c56074d347351f001ce2ae7162acdcfca90f4bc65172a80661e3 |

> **Catatan Signing:** APK v3.0 ditandatangani menggunakan sertifikat rilis khusus (`CN=ZukaTune, OU=Mobile, O=ZukaTune, L=Jakarta, ST=DKI Jakarta, C=ID`, SHA-256: `7f912990529c1d29c9e17ea75cddba518d2bbad17d43b7ab21e63ba7bf77a6f9`). Jika sebelumnya terpasang versi bertanda tangan debug, hapus instalasi versi lama terlebih dahulu sebelum menginstal v3.0.
