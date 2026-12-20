# TV

A live-TV player for M3U playlists, in Kotlin and Jetpack Compose.

Paste an M3U/M3U8 address or import a file from the device. The app reads the channels, keeps them
on the phone, and plays them with ExoPlayer (HLS). Channels are grouped by `group-title`, with the
logo each entry carries, and the ones you use are one long press away from the favourites list.

## What it does

- **Import** a playlist from an `http(s)` address or a file (`.m3u`, `.m3u8`), and refresh it on demand.
  The last refresh time is shown; a playlist older than a day is marked stale, because stream
  addresses rot.
- **Channels** grouped by their `group-title` (or `#EXTGRP`), each row carrying its `tvg-logo`, with
  search over names and groups.
- **Favourites** kept by stream address, so they survive a refresh that reorders the playlist.
- **Player**: full screen, HLS, live badge, mute, full-screen toggle, and a "this channel did not
  start" state with a retry that never blocks the list.
- **Updates**: in-app, from GitHub Releases (`apk-v<versionCode>`), signature-checked against the
  installed app before the installer is opened.
- Arabic and English interface (MSA), light and dark, 12 text sizes.

## Build

CI builds every push: `.github/workflows/build.yml` runs lint, unit tests, then assembles and
publishes the signed release APK on `main`. Releases are tagged `apk-v<versionCode>`, which is what
the in-app updater reads.

Release signing uses four repository secrets, and nothing else:

| Secret | What it is |
| --- | --- |
| `TV_KEYSTORE_BASE64` | the release keystore, base64-encoded |
| `TV_STORE_PASSWORD` | keystore password |
| `TV_KEY_ALIAS` | key alias |
| `TV_KEY_PASSWORD` | key password |

There is no signing material in the repository and no fallback to the debug key.

## Tests

`app/src/test` holds the playlist parser's tests: attributes, groups, `#EXTGRP`, `#EXTVLCOPT` lines,
byte-order marks, CRLF, duplicate addresses, and names that contain commas.

```bash
gradle :app:testReleaseUnitTest
```
