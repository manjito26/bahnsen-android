# Bahnsen Library for Android

Android client for the public [Bahnsen Institute lecture library](https://portal.ascensionkirk.com/bahnsen) (`Bahnsen Library V5.1`). Catalog browsing, search, background audio, synced caption stage, Enhance, built-in Bible / WCF / Institutes panels, and a GitHub Releases updater.

Visual and feature parity target: the live web portal at `https://portal.ascensionkirk.com/bahnsen/`.

## Architecture

```
app/
  src/main/     Compose portal UI, Room catalog cache, Media3 playback, OkHttp API
  src/direct/   in-app GitHub Releases updater + FileProvider + REQUEST_INSTALL_PACKAGES
  src/play/     no-op updater (Play-compliant)
```

| Layer | Stack |
| --- | --- |
| UI | Kotlin, Jetpack Compose, portal color tokens, bundled `DM Sans` + `Literata` |
| Playback | AndroidX Media3 ExoPlayer + HLS + `/stream` Enhance + `MediaSessionService` |
| Persistence | Room (catalog, resume / Continue Listening, transcript cache) |
| Network | OkHttp + Kotlinx Serialization |
| Distribution | `direct` and `play` product flavors |

Playback is always resolved through the backend. `GET /playback?file=<mp3_path>` returns `{ mode: "mp3" \| "hls", path }`. Enhance uses `GET /stream/<path>?t=&enhance=e3` and preserves position when toggling.

### Backend (public, no auth)

Base URL: `https://portal.ascensionkirk.com/bahnsen`

- `GET /catalog` and `GET /catalog?summary=1` — series list + counts
- `GET /catalog/series?name=` — lessons for one series (`bible_text`, `sermon_page`)
- `GET /playback?file=` — media mode + path
- `GET /audio/<path>` — MP3, HLS playlist, `.srt`, `.txt`
- `GET /stream/<path>?t=&enhance=e3` — ffmpeg / remastered audio
- `GET /enhance/status` and `GET /enhance/latency?mode=e3`
- `POST /search/v2` (`phrase=`) and `GET /suggest/v2?q=`
- `GET /kjv`, `POST /kjv/parse`, `GET /sermon_meta`
- `GET /wcf`, `/wcf/catalog`, `POST /wcf/parse`
- `GET /institutes`, `/institutes/versions`, `/institutes/catalog`, `POST /institutes/parse`
- `GET /books`, `/books/{id}`, `/books/{id}/chapter/{n}`
- `GET /download_txt/<path>`
- `GET /tts/status`

## Local build

Requirements: JDK 17+, Android SDK 35.

```bash
./gradlew testDirectDebugUnitTest assembleDirectDebug assemblePlayDebug
```

Version is `0.3.0` / `versionCode 3` by default, overridable at build time:

```bash
./gradlew :app:assembleDirectRelease -PversionName=0.3.0 -PversionCode=3
```

The [release workflow](.github/workflows/release.yml) passes `-PversionName="${TAG#v}"` so a git tag `v0.3.0` stamps the APK `versionName` to match `latest.json`.

CI runs JVM unit tests on every PR. A separate `emulator-test` job (`reactivecircus/android-emulator-runner@v2`) runs `connectedDirectDebugAndroidTest` on API 34 and uploads phone-layout screenshots.

## GitHub Releases & secrets

Tag `v0.3.0`. The release workflow builds a signed `direct` APK and uploads:

- `bahnsen-android-direct-v<version>.apk`
- `latest.json` (`versionCode`, `versionName`, `apkUrl`, `sha256`, `sizeBytes`, `minSdk`, `releaseNotes`)

Repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

The in-app updater (`direct` flavor) reads GitHub Releases `latest.json`, verifies SHA-256, and installs via `PackageInstaller` / FileProvider.

## App features (v0.3.0)

- Phone-safe portal chrome: Bahnsen “B” monogram, ellipsizing `Bahnsen Library` + `V5.1`, List / Split, SermonAudio, always-visible Settings — with `statusBars` / `navigationBars` / `ime` padding
- Search · Listen · Read with a full-width single-line input and stacked Search / CLEAR on phones
- Search · Listen · Read, CLEAR, suggestions, grouped SERIES / LESSONS / keyword hits with highlighted matches
- Index of 148 series / 1784 lessons, nested series, selected row (pale crimson + left bar)
- Continue Listening (last 40 lectures, resume clocks, per-row remove, Clear)
- Dark player stage: Download Text, −5s / +5s, red Play/Pause, Enhance, 75–150% speed, gold seekbar
- Caption stage (Literata cascade, gold current line, tap-to-seek) and Read mode
- Built-in Bible dock: NKJV/KJV/ASV, book/chapter/verse, A/M/H auto-follow, gold quoted verse
- WCF and Calvin’s Institutes panels from `/sermon_meta` + parse endpoints
- Bahnsen Books (`/books`) study sheet
- Background audio, lock-screen / Bluetooth controls, per-lecture resume
- `direct` in-app APK updater as described above

## License

Lecture recordings are released into the public domain by the Bahnsen Institute. This client is provided for personal study of that library.
