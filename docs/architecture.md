# Kazetsumi: architecture

```
┌──────────────────────────────────────────────┐
│ UI: Kotlin + Compose (Material 3 Expressive) │  screens, navigation, notifications
├──────────────────────────────────────────────┤
│ App layer: ViewModels, WorkManager, stores   │  library, download queue, settings
├──────────────────────────────────────────────┤
│ Source pack (DexClassLoader)                 │  native Browse sources, site lists
├──────────────────────────────────────────────┤
│ Engine bridge (Kotlin)                       │  starts the Python process, parses
│                                              │  JSON lines, cancels, resumes
├──────────────────────────────────────────────┤
│ Wrapper (Python, GPL-2.0-only)               │  calls the gallery-dl API, emits
│                                              │  events, installs the DoH resolver
├──────────────────────────────────────────────┤
│ gallery-dl (unchanged upstream copy)         │  replaceable by an engine update
└──────────────────────────────────────────────┘
```

## Licensing boundary

gallery-dl is licensed GPL-2.0-only. It always runs in a **separate process**: the app starts a
bundled CPython (`libkzpy.so`, a small NDK launcher) with the wrapper `kazetsumi_engine` and reads
its output. Python is never loaded into the app process, so the Apache-2.0 libraries the app uses
(AndroidX, Compose, OkHttp, Haze) are never linked with gallery-dl. The wrapper imports
gallery-dl and is GPL-2.0-only itself.

Do not copy code from other projects unless its licence is compatible and the file keeps its
licence header.

## Engine protocol

The wrapper prints one JSON object per line on stdout:

| Event | Fields |
|---|---|
| `extractor` | site category, subcategory, whether the URL is supported |
| `manga` | title, cover URL, description, chapter count |
| `chapter` | URL, number, minor number, title, language, volume, release date |
| `page` | chapter, page, count, file path, bytes |
| `page_url` | page, count, image URL, HTTP headers (for online reading) |
| `done` | chapter, files written, skipped |
| `error` | kind (`blocked_dns`, `blocked_sni`, `login_required`, `cloudflare`, `site_changed`, `not_found`, `network`), message |

Commands: `probe`, `list`, `download`, `pages`, `sites` (`engine/python/kazetsumi_engine/__main__.py`).
A subclass of `gallery_dl.job.Job` that overrides `handle_queue` lists chapters with their
metadata; `PagesJob` lists image URLs for online reading without writing files; a subclass of
`DownloadJob` that overrides `handle_url` reports per-page progress and clamps overly long path
segments to fit Android storage limits.

The runtime is the official CPython for Android from python.org plus gallery-dl's pure-Python
dependencies (`requests`, `urllib3`, `idna`, `certifi`, `charset-normalizer`), pinned by SHA-256
in `engine/requirements.lock` and `engine/python.lock`.

## Network blocking

Some networks block manga sites by DNS or by SNI.

- DNS-over-HTTPS for gallery-dl (the wrapper patches `socket.getaddrinfo`), for the app's own
  HTTP client, and as a fallback for WebView pages that fail to load.
- SNI blocking cannot be solved by DoH; the error page points to Android's Private DNS or a VPN.
- Errors name the cause and one fix, never a traceback.

## Sources and Browse

Native sources implement `MangaSource` from the `source-api` module (repository
`kazetsumi-sources`, a git submodule here). They ship as a signed source pack, so sources can be
updated without a new APK. Downloads always go through gallery-dl.

Every other site opens in the built-in browser: on each page change the app asks the engine
whether gallery-dl supports the URL and shows a Download button if it does. WebView cookies are
passed to gallery-dl for logins and Cloudflare.

## Background downloads

- WorkManager with a foreground service; downloads continue when the app is closed.
- Only short strings go into WorkManager input data (10 KB limit).
- gallery-dl skips existing files, so a download resumes after a kill or a network loss. If a
  chapter folder was deleted, stale download-archive entries are ignored so re-downloading writes
  its files again.
- Download format can be set to **Images**, **PDF** (Original / Balanced / Compact scaling), or
  **CBZ**: PDF and CBZ modes stage images in private cache, pack them into one `.pdf` or `.cbz`
  file in the download folder, index only that file, and remove the staged images so individual
  pages never clutter the gallery.
- Parallel downloads (1–3) distribute chapters across separate WorkManager chains; failed or
  cancelled items keep their request metadata for one-tap Retry.
- Optional background new-chapter checks (`UpdatesWorker`) run periodically for bookmarked
  native-source titles and can also be triggered by pull-to-refresh in Library or Refresh in
  Updates. With the automatic download setting on, the chapters a check finds new are queued oldest
  first through the normal download queue.
- Pause all cancels the WorkManager chains and remembers the ids as paused; Resume all, Retry, and
  Start now queue a new copy and hide the old entry (ids kept in the `downloads` preferences until
  Clear finished). Start now runs in its own `downloads-now` chain.
- Notifications show progress, then Open or the failure reason with Retry.

## Library data and backups

- `LibraryStore` keeps `files/library.json` (manga, chapters, read history, last read page,
  category, the reading mode chosen per manga, and the latest chapters found by update checks).
- `ChapterScan` compares a check with what is known and records new chapters as `ChapterUpdate`
  entries (at most 50 per manga); `UpdateFeed` lists them for the Updates page and counts the ones
  found since the page was last opened.
- `MangaChapter.merge` joins a source's chapter list with the downloaded chapters, so the manga
  page shows both in one list and still works offline or when the site drops a chapter.
- More > Backup writes a `kazetsumi-backup` JSON file (format version 1) with the Library, read
  history, and settings (`Settings.exportValues`). Restore merges: current entries win, read
  history is joined, and backed-up chapters are kept only when their files exist on the device.
  Cookies and engine files are not part of a backup.
- Custom categories, search history, and layout choices are settings; the Recently viewed list is
  a separate `RecentStore` (SharedPreferences, not backed up). A cover picked from a reader page is
  a file in `files/covers/` and is kept when later downloads bring the source's cover.
- `ReadingProgress` picks the Continue reading chapter and the next unread chapters to download;
  `ReaderModes` picks the reading mode (per manga, then by chapter language, then the global
  setting).

## Engine updates

Each APK bundles a tested gallery-dl. More, Update engine downloads the newest wheel from PyPI,
checks the SHA-256 PyPI publishes, runs a self-test and rolls back if it fails. If a new
gallery-dl needs newer dependencies, the app asks for an APK update instead.

When a site change breaks an extractor before a fixed gallery-dl release is out, a small runtime
fix goes in `engine/python/kazetsumi_engine/site_fixes.py`. gallery-dl's files stay unchanged and
its own result wins when it has one. Remove a fix once the bundled gallery-dl has it.

## Saving and sharing

- `SaveActions` writes a chapter, or several merged in reading order, as PDF or CBZ to a document
  the user picked through the Storage Access Framework, so no storage permission is needed. A
  chapter already downloaded in that format is copied as is. An unfinished file is deleted.
- `ShareActions` sends a chapter's pages through an Android share intent with the manga title,
  chapter and cover as extras: to [Kazeko](https://kazeko.kouzen.my.id), a separate manga
  translator app, when it is installed, else to an app the user picks. The two apps share no code.
