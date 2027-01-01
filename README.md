# Vimo

**A privacy-first YouTube and YouTube Music client for Android.**

Vimo is built with Jetpack Compose and Material 3. Its recommendation engine, **VimoNeuro**, runs entirely on your phone — no account, no cloud, no tracking.

---

## Highlights

- **Video and music in one app** — watch videos, Shorts and live streams, or switch to the music player with synced lyrics
- **On-device recommendations** — VimoNeuro learns your taste locally and never uploads it
- **No sign-in needed** — the app works without a Google account
- **Background playback** — audio keeps playing with the screen off, plus Picture-in-Picture video
- **Clean playback** — SponsorBlock, DeArrow and Return YouTube Dislike built in
- **Offline downloads** — save video or audio and watch without a connection
- **Bring your data** — import subscriptions, playlists and history from YouTube, NewPipe and LibreTube
- **Your feed, your rules** — block channels and topics, hide watched videos, reorder your home tabs
- **Playback control** — speed, pitch, audio-only mode, queue and local playlists

## Download

Grab an APK from the [Releases page](https://github.com/mdtt63729-ui/Vimo/releases/latest).

| Device | GitHub build | FOSS build |
| :--- | :--- | :--- |
| Most phones and tablets (64-bit) | `vimo-arm64-v8a.apk` | `vimo-foss-arm64-v8a.apk` |
| Older 32-bit phones | `vimo-armeabi-v7a.apk` | `vimo-foss-armeabi-v7a.apk` |
| Any device (universal, larger) | `vimo.apk` | `vimo-foss.apk` |

- **Not sure which one?** `vimo-arm64-v8a.apk` covers almost every phone; `vimo.apk` runs on all of them.
- **GitHub build** — updates itself from this repository's releases.
- **FOSS build** — same app without the built-in updater and Discord integration.
- **Auth build** — `vimo-auth.apk` adds YouTube sign-in and installs beside the others as `aos.vimo.auth`.
- Every release ships a `checksums.txt` with the SHA-256 of each APK.
- Nightly builds come from the rolling `nightly` release on this repository.

**Minimum requirement:** Android 8.0 (API 26)

## Updating

The GitHub build checks this repository's GitHub Releases for a newer version and installs the APK from inside the app. Nightly builds update the same way from the `nightly` release.

## Build from source

```bash
./gradlew assembleGithubRelease
```

- JDK 21 and the Android SDK are required.
- Release signing reads the Actions secrets `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`; see `.github/workflows/build.yml`.
- The FOSS flavor builds without the updater: `./gradlew assembleFossRelease`.

## Project layout

| Path | What it holds |
| :--- | :--- |
| `app/` | The Android app: UI, player, data layer, downloads |
| `auth/` | YouTube sign-in modules (used by the auth flavor) |
| `benchmark/` | Startup and performance benchmarks |
| `.github/workflows/` | CI, tests, lint and release builds |

## License

Vimo is released under the **GNU General Public License v3.0**. See [License](License) for the full text.

Third-party libraries and credits are listed in the app under **Settings → About → Open source notices**.
