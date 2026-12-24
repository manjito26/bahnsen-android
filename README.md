# Bahnsen Institute for Android

Android client for the public [Bahnsen Institute lecture library](https://portal.ascensionkirk.com/bahnsen): 148 series, 1,784 lectures, synced transcripts, and background audio.

Phase 1 ships as a sideloaded APK (GitHub Releases + [Obtainium](https://github.com/ImranR98/Obtainium)) with a built-in updater. A `play` product flavor is included so a future Play Store build can omit `REQUEST_INSTALL_PACKAGES`.

## Architecture

```
app/
  src/main/     shared app: Compose UI, Room catalog cache, Media3 playback, OkHttp API
  src/direct/   in-app GitHub Releases updater + FileProvider + REQUEST_INSTALL_PACKAGES
  src/play/     no-op updater (Play-compliant)
```

| Layer | Stack |
| --- | --- |
| UI | Kotlin, Jetpack Compose, Material 3 |
| Playback | AndroidX Media3 ExoPlayer + HLS + `MediaSessionService` |
| Persistence | Room (catalog, resume positions, completion, transcript cache) |
| Network | OkHttp + Kotlinx Serialization |
| Distribution | `direct` and `play` product flavors |

**Playback is always resolved through the backend.** `GET /playback?file=<mp3_path>` returns `{ mode: "mp3" \| "hls", path }`. Direct `.mp3` URLs 404 for hundreds of lectures that only exist as HLS (`…/index.m3u8`). Three lectures have no audio; the player surfaces that instead of failing silently.

### Backend (public, no auth)

Base URL: `https://portal.ascensionkirk.com/bahnsen`

- `GET /catalog` — full catalog (`series_by_name` → `lessons[]`)
- `GET /catalog?summary=1` — series list + counts
- `GET /playback?file=<url-encoded mp3_path>` — media mode + path
- `GET /audio/<path>` — MP3, HLS playlist, or `.srt` transcript
- `POST /search/v2` (`phrase=`) and `GET /suggest/v2?q=` — Meilisearch
- `GET /sermon_meta?path=` — optional per-lecture metadata

## Local build

Requirements: JDK 17+, Android SDK 35.

```bash
./gradlew testDirectDebugUnitTest assembleDirectDebug assemblePlayDebug
```

Debug APKs:

- `app/build/outputs/apk/direct/debug/`
- `app/build/outputs/apk/play/debug/`

Release (unsigned unless you pass signing env vars):

```bash
./gradlew :app:assembleDirectRelease
```

Signing env vars (used by `release.yml`):

| Variable | Purpose |
| --- | --- |
| `KEYSTORE_FILE` | Path to the `.jks` / `.keystore` |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias |
| `KEY_PASSWORD` | Key password |

## GitHub Releases & secrets

Create a tag `v1.0.0` (must match `versionName` in `app/build.gradle.kts`). The [release workflow](.github/workflows/release.yml) builds a signed `direct` APK and uploads:

- `bahnsen-android-direct-v<version>.apk`
- `latest.json` (`versionCode`, `versionName`, `apkUrl`, `sha256`, `sizeBytes`, `minSdk`, `releaseNotes`)

Repository secrets:

1. `KEYSTORE_BASE64` — `base64 -w0 release.jks`
2. `KEYSTORE_PASSWORD`
3. `KEY_ALIAS`
4. `KEY_PASSWORD`

Generate a keystore (keep it off git):

```bash
keytool -genkeypair -keystore release.jks -alias bahnsen \
  -keyalg RSA -keysize 2048 -validity 36500 \
  -dname "CN=Bahnsen Institute"
base64 -w0 release.jks > release.jks.b64
```

The in-app updater reads `https://api.github.com/repos/manjito26/bahnsen-android/releases/latest` and the `latest.json` asset. Checks are rate-limited to once per 12 hours (Settings → Check for updates forces a check). Downloads are resumable, SHA-256 verified, and installed via `PackageInstaller` / `FileProvider` after `canRequestPackageInstalls()`.

## Obtainium

1. Install [Obtainium](https://github.com/ImranR98/Obtainium/releases).
2. Add app → source **GitHub**, URL `https://github.com/manjito26/bahnsen-android`.
3. Allow installing unknown apps if prompted.
4. Obtainium tracks GitHub Release APKs; the in-app updater can also notify you of new tags.

Alternatively download the `direct` APK from [Releases](https://github.com/manjito26/bahnsen-android/releases) and install it directly.

## App features (Phase 1)

- Cached catalog, home / continue listening, series browser (filter + sort), series detail with progress/completed badges
- Online search + suggestions (`/search/v2`, `/suggest/v2`)
- Background audio, media notification, lock screen and headset/Bluetooth media buttons, audio focus
- Mini-player + Now Playing: play/pause, 15s back / 30s forward, scrub, 0.75×–2.5× speed (pitch preserved), sleep timer, per-lecture resume and completion
- Synced SRT transcripts: auto-scroll, tap-to-seek, in-transcript search, copy/share quote with title + timestamp
- `direct` in-app APK updater as described above

## License

Lecture recordings are released into the public domain by the Bahnsen Institute. This client is provided for personal study of that library.
