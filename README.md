# Bahnsen Library for Android

Android client for the public [Bahnsen Institute lecture library](https://www.bahnseninstitute.com/collection) (`Bahnsen Collection`). Catalog browsing, search, background audio, synced caption stage, Enhance, built-in Bible / WCF / Institutes panels, and a GitHub Releases updater.

Visual and feature parity target: the live web library at `https://www.bahnseninstitute.com/collection/`.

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

Playback is always resolved through the backend. `GET /playback?file=<mp3_path>` returns media URLs plus ordered B2 fallback lists (`audio_fallback`, `rendered_audio_fallback`, `transcript_fallback`). Native playback streams bucket-first (V2 → V1 → portal, then HLS) and walks the next URL on HTTP/source errors without losing position. Enhance uses `GET /stream/<path>?t=&enhance=e3` and preserves position when toggling.

### Backend (public, no auth)

Base URL: `https://www.bahnseninstitute.com/collection`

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
- `GET /download_txt/<path>`
- `GET /tts/status`

## Local build

Requirements: JDK 17+, Android SDK 35.

```bash
./gradlew testDirectDebugUnitTest assembleDirectDebug assemblePlayDebug
```

Version is `0.6.0` / `versionCode 13` by default, overridable at build time:

```bash
./gradlew :app:assembleDirectRelease -PversionName=0.6.0 -PversionCode=13
```

The [release workflow](.github/workflows/release.yml) passes `-PversionName="${TAG#v}"` so a git tag `v0.5.0` stamps the APK `versionName` to match `latest.json`.

CI runs JVM unit tests on every PR. A separate `emulator-test` job enables `/dev/kvm` on `ubuntu-latest`, then `reactivecircus/android-emulator-runner@v2` runs `connectedDirectDebugAndroidTest` on API 34 and uploads phone-layout screenshots.

## GitHub Releases & secrets

Tag `v0.5.0`. The release workflow builds a signed `direct` APK and uploads:

- `bahnsen-android-direct-v<version>.apk`
- `latest.json` (`versionCode`, `versionName`, `apkUrl`, `sha256`, `sizeBytes`, `minSdk`, `releaseNotes`)

Repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

The in-app updater (`direct` flavor) reads GitHub Releases `latest.json`, verifies SHA-256, and installs via `PackageInstaller` / FileProvider.

## App features (v0.6.0)

- Phone chrome matches Collection V5.3: charcoal header, gold crest shield, **The Bahnsen Institute** lockup, gold **SEARCH | PLAYER** pill, List, Settings (no SermonAudio brand, button, or link)
- SEARCH tab: cream page, white cards with beige borders, full-width search field, 50/50 Search / CLEAR, Continue Listening, scrolling Index, slim NOW PLAYING mini-bar (crimson Play/Pause)
- PLAYER tab: full-screen dark stage with −5s / +5s / Enhance / `100% ▾` speed, gold Play/Pause and seek thumb, left-aligned sentence Read transcript, docked Bible bar. Download Text is hidden on phones and lives in the wide Split View transport row.
- Search · Listen · Read, CLEAR, suggestions, grouped SERIES / LESSONS / keyword hits with highlighted matches
- Index of 148 series / 1784 lessons, nested series, `← Series` back pill, tinted `n/N` lesson pills, Play on the right
- Continue Listening (last 40 lectures, `Series · #` subtitles, resume clocks, per-row remove, Clear)
- Dark player stage: −5s / +5s, gold Play/Pause, Enhance, 75–150% speed, gold seek thumb
- Bucket-first Backblaze B2 playback and transcripts (V2 → V1 → portal, then HLS). On a source 404/5xx the player advances to the next URL at the current timestamp. A compact Rendered / Original toggle appears only when `v2_audio` is available. Rendered playback prefers a `v2/audio`-aligned SRT (or `rendered_srt_url` / `v2_audio_srt_url`) before `transcript_fallback`; Room stores the preferred SRT URL so a newer v2 transcript replaces a stale v1 cache, and cues reload when the toggle changes that URL
- Offline mode: auto-cache MP3 + `.srt` after 8 seconds of listening (7-day TTL), explicit Save / Download Series (pinned, never auto-evicted), local-first ExoPlayer and transcripts, Offline filter plus auto-switch when the device is offline
- Settings → Offline storage: usage, auto-cache toggle, 500 MB / 1 GB / 2 GB / Unlimited cap, clear auto-cache or all downloads
- Caption stage (left-aligned Literata cascade, gold current line, tap-to-seek) and sentence Read transcript with gold current-sentence highlight
- Built-in Bible dock: NKJV/KJV/ASV/WCF/Institutes, book/chapter/verse, `A` opens the passage sheet
- WCF and Calvin’s Institutes panels from `/sermon_meta` + parse endpoints
- Background audio, lock-screen / Bluetooth controls, per-lecture resume
- `direct` in-app APK updater: slim home bar (`vX.Y.Z available` · **Update now** · **No thanks**) and Settings **Update now** / progress / Install / Allow unknown apps after **Check for updates**

## License

Lecture recordings are released into the public domain by the Bahnsen Institute. This client is provided for personal study of that library.
