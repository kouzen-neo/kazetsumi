<div align="center">
  <img src="docs/assets/app_icon.png" width="100" alt="Kazetsumi logo" />
  <h1>Kazetsumi</h1>

  <p>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache_2.0-blue.svg?style=for-the-badge" alt="License: Apache 2.0"></a>
    <a href="https://github.com/kouzen-neo/kazetsumi/releases"><img src="https://img.shields.io/github/v/release/kouzen-neo/kazetsumi?style=for-the-badge&color=7CC4FF" alt="Latest release"></a>
    <a href="https://developer.android.com"><img src="https://img.shields.io/badge/Android-API%2026%2B-3DDC84.svg?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+"></a>
    <a href="https://github.com/mikf/gallery-dl"><img src="https://img.shields.io/badge/gallery--dl-1.32.23-14213D.svg?style=for-the-badge" alt="gallery-dl 1.32.23"></a>
    <a href="https://www.python.org/downloads/android/"><img src="https://img.shields.io/badge/Python-3.14-3776AB.svg?style=for-the-badge&logo=python&logoColor=white" alt="Python 3.14"></a>
    <a href="https://developer.android.com/compose"><img src="https://img.shields.io/badge/Jetpack_Compose-Material_3_Expressive-7CC4FF.svg?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose"></a>
  </p>

  <p>
    <a href="README.md"><img src="https://img.shields.io/badge/EN-0078D4.svg?style=for-the-badge" alt="English"></a>
    <a href="README.id.md"><img src="https://img.shields.io/badge/ID-6e7681.svg?style=for-the-badge" alt="Bahasa Indonesia"></a>
  </p>
</div>

Kazetsumi is an Android manga downloader built around [gallery-dl](https://github.com/mikf/gallery-dl).
Browse manga sites natively, open any other site in the built-in browser, download chapters in
the background, and read them offline.

<p align="center">
  <img src="docs/screenshots/library.webp" width="24%" alt="Library">
  <img src="docs/screenshots/browse.webp" width="24%" alt="Browse">
  <img src="docs/screenshots/downloads.webp" width="24%" alt="Downloads">
  <img src="docs/screenshots/browser.webp" width="24%" alt="Browser">
  <br>
  <sub>Library · Browse · Downloads · Browser</sub>
</p>

---

## Features

- **Native Browse**: popular, latest, search, and status and genre filters. Sources come as a
  signed source pack that updates without a new app version.
- **Built-in browser for everything else**: a Download button appears on every page gallery-dl
  supports. Tabs, address suggestions for supported sites, a start page of popular manga sites,
  and ad blocking with AdGuard's filter lists (downloaded at runtime).
- **Background downloads**: a queue with notifications, per-item retry, and configurable parallel
  downloads (1–3) that resumes after interruptions. Save chapters as images, a single PDF
  (Original / Balanced / Compact quality), or a single CBZ per chapter (so individual pages do not
  clutter the gallery) in `Download/Kazetsumi` (or the app's own folder).
- **Library and reader**: downloaded and bookmarked manga in a searchable, sortable, filterable
  cover grid with simple categories (Reading, Completed, and your own), pull-to-refresh and
  optional background new-chapter checks, chapter release dates, read/unread tracking, a reader
  supporting Webtoon, Paged RTL (manga), and Paged LTR modes with zoom, brightness, keep-screen-on,
  resume page, and Next/Previous chapter controls for local images, PDFs, CBZs, and online
  chapters.
- **One page per manga**: every chapter with its download state, whether the manga was opened from
  Browse, Library, or Updates. Tap a chapter to read it, online or downloaded; long-press to select.
- **Updates**: the new chapters found for bookmarked manga, newest first, ready to read or download.
- **Save as PDF or CBZ**: one chapter, several files, or several chapters in one file, to any place
  you pick in the system file manager.
- **Quick catch-up**: Continue reading, Mark previous as read, Download next unread chapters,
  optional automatic downloads of new chapters, volume-key page turns, a reading mode remembered
  per manga, and an In library badge in Browse.
- **Backup and restore**: the Library, read progress, and settings in one JSON file.
- **Library and reader extras**: list layout, chapter order and hide read,
  swipe actions, page/clock/battery line, reader background and border trimming, long-press a page
  to share, save, or set as cover, delete after reading, storage use, and statistics.
- **Downloads and Browse extras**: Pause/Resume all and Start now, recent searches, Recently
  viewed, Search all sources, and launcher shortcuts.
- **Share pages**: hands a chapter's pages to another app, or straight to
  [Kazeko](https://kazeko.kouzen.my.id) for translation when it is installed.
- **Blocked sites**: DNS-over-HTTPS for downloads, and as a fallback for pages that fail to load.
- **Engine updates**: More > Download engine installs the newest gallery-dl from PyPI, checks its
  SHA-256 and rolls back if it does not start.
- **Look**: Material 3 Expressive, monochrome or wallpaper colors, light, dark and pure black.

## Download

Get the APK from [Releases](https://github.com/kouzen-neo/kazetsumi/releases): `arm64-v8a` for
most phones. Then install the Browse sources in the app: More > Sources > Check for updates.
Changes per version: [CHANGELOG.md](CHANGELOG.md).

---

## How it works

gallery-dl is Python. The app ships the official CPython for Android from python.org and runs
gallery-dl as a **separate process**: `libkzpy.so` is a small launcher built with the NDK, and
`kazetsumi_engine` is a wrapper that reports progress as JSON lines.

```
app (Kotlin, Compose)  --ProcessBuilder-->  libkzpy.so -m kazetsumi_engine <command> <url>
                       <--JSON lines-------   gallery-dl (unchanged)
```

Details: [`docs/architecture.md`](docs/architecture.md). UI rules: [`docs/design.md`](docs/design.md).

### Source packs

Release builds carry no Browse sources. They come from the
[`kazetsumi-sources`](https://github.com/Notko-dump/kazetsumi-sources) repository (a git
submodule here) as a signed `.kzs` pack:

- `source-api`: the contract (`MangaSource`, `SourcePack`, `SOURCE_API_VERSION`).
- `sources`: the pack. Debug builds compile it in, so sources can be worked on without a pack.

The app downloads the newest pack from that repository's releases (More, Sources), checks its
ECDSA signature against the public key in `sites/PackFile.kt`, refuses a pack built for another
`SOURCE_API_VERSION`, and loads it with a `DexClassLoader`. To add a site, see the
`kazetsumi-sources` README.

---

## Build

Needs JDK 21, Python 3.14, and the Android SDK (platform 37, build-tools 37.0.0, NDK 26.3).
`nix develop` (Nix flake) or the `Dockerfile` provides all of it. To contribute, see
[CONTRIBUTING.md](CONTRIBUTING.md).

```sh
git submodule update --init                   # source API and pack
tools/prepare-engine.sh                       # CPython + wheels (SHA-256 pinned), builds the launcher
./gradlew assembleDebug -PabiFilter=x86_64    # emulator
./gradlew assembleRelease -PabiFilter=arm64-v8a
./gradlew testDebugUnitTest
python3 -m unittest discover -s engine/python/tests -t engine/python
```

- `KAZETSUMI_ABIS=x86_64 tools/prepare-engine.sh` prepares one ABI. Engine files go to
  `app/src/main/engine-generated/` (git-ignored); the build stops with a clear message if they
  are missing.
- Release signing reads `keystore.properties` (see `keystore.properties.example`). Without it,
  the debug keystore signs release builds for testing.
- Supported ABIs: `arm64-v8a` and `x86_64`. python.org publishes no 32-bit Android builds.
- CI (`.github/workflows/ci.yml`) runs the engine tests, the unit tests and an x86_64 build on
  every push and pull request, plus ktlint and Android Lint. The Docker and Nix workflows build
  inside the `Dockerfile` and the flake's dev shell.

### Updating the bundled gallery-dl

Put the new wheel URL and SHA-256 from `https://pypi.org/pypi/gallery-dl/json` into
`engine/requirements.lock` and run `tools/prepare-engine.sh`. When a site change breaks an
extractor before a fixed gallery-dl release is out, a small runtime fix can go in
`engine/python/kazetsumi_engine/site_fixes.py`; remove it once gallery-dl has the fix.

---

## Support

<a href="https://ko-fi.com/kouzenakashi"><img src="https://ko-fi.com/img/githubbutton_sm.svg" height="36" alt="Support me on Ko-fi"></a>
<a href="https://github.com/kouzen-neo/kouzen-neo/blob/main/images/qris.png"><img src="https://raw.githubusercontent.com/kouzen-neo/kouzen-neo/main/images/qris-button.png" height="36" alt="Support with QRIS (Indonesia)"></a>

## Licences

- gallery-dl: GPL-2.0-only, by Mike Fährmann. Bundled unchanged as a separate program.
- `engine/` (wrapper and launcher): GPL-2.0-only, because it imports gallery-dl
  ([engine/LICENSE](engine/LICENSE)).
- CPython: PSF License. requests, urllib3, idna, certifi, charset-normalizer: their own
  permissive licences.
- Google Sans Flex font: SIL Open Font License 1.1 (`app/src/main/assets/licenses/`).
- Launcher icon: outlined from JetBrains Mono ExtraBold (SIL Open Font License 1.1) by
  `tools/make_launcher_icon.py`; no font file ships.
- The Android app: Apache License 2.0, see [LICENSE](LICENSE).
