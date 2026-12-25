# Changelog

All notable changes to Kazetsumi are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [v0.6.0] - 2026-12-25

### Added

- **Updates.** New chapters of bookmarked manga in one list, newest first, to read or download. Open
  it from the Library header, which counts the new ones, or from More.
- **Save as PDF or CBZ.** Pick the place in the system file manager: one chapter, one file per
  chapter, or several chapters in one file. This replaces Share as PDF/CBZ and Merge volume.

### Changed

- **One page per manga.** Browse and Library open the same page: every chapter with its download
  state, also for chapters the site no longer lists. Tap reads, long press selects.
- **Slimmer manga header, Browse, and More.** One main button on the manga page, the source as the
  title of Browse, and settings grouped into short pages.
- **Kazeko stays out of the way.** The Translate button on every chapter is gone. "Send to Kazeko" is
  in the chapter menu when Kazeko is installed; otherwise the menu has "Share pages".
- **"To translate" is no longer a standard category.** Manga already in it stay there.

## [v0.5.0] - 2026-12-25

### Changed

- **gallery-dl 1.32.23.** Adds asurascans and fixes several sites, Rawkuma among them.

### Fixed

- **Chapter order.** Library lists chapters by number instead of by download time, so Next and
  Previous chapter, Continue reading, and Merge volume follow the series even when chapters were
  downloaded out of order. Existing libraries are sorted when the app opens.
- **Merged CBZ volumes.** Pages stay in reading order in every CBZ reader.
- **Sharing several chapters.** Chapters of a manga with a long title no longer replace each other
  in the share; a long title is shortened instead of the chapter number.
- **PDF and CBZ downloads no longer overwrite other chapters.** Titles in Japanese, Korean, and
  other scripts get their own folder instead of sharing "untitled", and a second version of the
  same chapter is saved next to the first one.

## [v0.4.0] - 2026-12-16

### Added

- **Backup and restore.** More > Backup saves the Library, read progress, and settings to a JSON
  file; Restore merges a backup into the current Library and skips chapters whose files are not on
  the device.
- **Continue reading and faster catch-up.** Library detail opens the chapter to continue in one
  tap, the chapter menu can mark a chapter and every earlier one as read, and manga detail can
  download the next 5, 10, or all unread chapters.
- **Reader shortcuts.** Turn pages with the volume keys (optional), get a Next chapter button at
  the last page, and keep a reading mode per manga; without one, Japanese chapters open right to
  left and Korean or Chinese chapters as webtoon.
- **Automatic downloads of new chapters.** An optional setting queues chapters found by the
  update check for bookmarked manga.
- **In library badge.** Browse marks manga that are already bookmarked or downloaded.
- **Chapter list options.** Library detail can list chapters oldest first, hide read chapters,
  and swipe a chapter right to toggle read or left to delete (with Undo).
- **List layout and custom categories.** Show the Library as a cover grid or a list, add your own
  categories next to Reading, To translate, and Completed, and filter by any category in use.
- **Reader display options.** An optional page, clock, and battery line, a black, gray, or white
  background, and trimming of plain page borders. Long-press a page to share it, save it to
  Pictures/Kazetsumi, or use it as the Library cover.
- **Download queue controls.** Pause all and Resume all, Start now for a queued chapter, and Retry
  that replaces the failed entry instead of adding a second one.
- **Storage.** Optionally delete a downloaded chapter after reading it to the end, see the space
  each manga uses, and a Statistics block in More.
- **Browse search.** Recent searches, a Recently viewed row, and Search all sources.
- **Launcher shortcuts.** Long-press the app icon for Library, Downloads, and Add link.

## [v0.3.0] - 2026-12-13

### Added

- **Reader upgrades.** Switch between Webtoon, Manga (Paged RTL), and Paged (LTR) modes, double-tap
  and pinch to zoom, keep screen on, adjust reader brightness, jump with the page slider, resume
  from the last read page, preload upcoming online pages, and step to Previous / Next chapters.
- **Library search, sort, categories, and update checks.** Search and sort Library (Recent, A–Z,
  Unread), tag manga as Reading / To translate / Completed, pull to refresh bookmarked manga for
  new chapters, and optionally enable periodic background checks.
- **CBZ downloads, PDF quality, and Merge volume.** Download chapters directly as CBZ (no gallery
  clutter), choose PDF quality (Original / Balanced / Compact), and merge multiple selected
  chapters in Library into a single PDF or CBZ volume.
- **Downloads Retry and parallel queues.** Retry failed or cancelled chapters in one tap and choose
  1–3 parallel downloads in More > Content.
- **App update checker, broken-source report, and language extra.** Check GitHub Releases for newer
  app versions in More > About, open the broken-source report template from source errors or More >
  Sources, and include the chapter's source language extra when sharing to a translator app.

### Fixed

- **In-app browser DoH reliability.** Automatically retry main-frame GET requests once on transient
  500/502/503/504 origin errors, and extend DoH rerouting to a host's subdomains so gallery images
  and sub-resources do not fail on first load.

## [v0.2.0] - 2026-12-13

### Added

- **PDF download format.** Choose Images or PDF in More > Content > Download format. PDF mode
  downloads pages into a private temporary folder, writes one `.pdf` file per chapter to the
  download folder, and skips indexing individual page images so the gallery stays uncluttered.
  The built-in reader, thumbnails, Share as PDF/CBZ, and Send to Kazeko all support PDF chapters.
- **Chapter release dates.** Show chapter publication dates on manga detail pages and link
  chapter lists when provided by the source pack or engine, plus download dates in Library.
- **Manga bookmarks.** Bookmark manga from detail pages to save them in Library without
  downloading chapters first, filter Library by All / Bookmarked / Downloaded, and keep
  bookmarked titles even when downloaded chapters are deleted.
- **Online chapter reader and reading progress.** Read chapters directly from manga detail pages
  and link chapter lists (offline when already downloaded, or online through the engine), with
  automatic read tracking and Mark as read / unread in Library.
- **Backward-compatible source packs.** Supports source pack API 1 and API 2 so previously
  installed API 1 packs keep working until updated to the newest pack.

### Fixed

- **Missing downloads in Library or Download folder.** Clamp overly long manga/chapter titles to
  fit Android storage filename limits, ignore stale download-archive entries when a chapter folder
  was deleted before re-downloading, and report an error if zero pages are saved instead of
  silently dropping the chapter.

## [v0.1.0] - 2026-12-11

Initial release.

### Added

- **Downloads through gallery-dl.** The official CPython for Android runs gallery-dl 1.32.22 in a
  separate process. Chapters download in the background with a notification, survive the app
  being closed, and resume after a lost connection. Saved to `Download/Kazetsumi`, or to the
  app's own folder.
- **Native Browse.** Popular, latest and search, with status and genre filters and a chapter
  language choice (All, EN, JP, KR, CN). Sources come as a signed source pack from
  [kazetsumi-sources](https://github.com/Notko-dump/kazetsumi-sources): More > Sources > Check for
  updates, or Install from a file. A new pack updates the sources without a new app version.
- **Built-in browser.** Tabs, a start page of popular manga sites, suggestions for supported sites
  while typing an address, and a Download button on every page gallery-dl supports. Ad blocking
  with AdGuard's filter lists, downloaded at runtime.
- **Library and reader.** Downloaded manga as a cover grid; tap a chapter to read it in a vertical
  reader. Share a chapter as CBZ or PDF, or delete it; long-press to select several chapters.
- **Translate.** Sends a chapter to a translator app with its manga title, chapter and cover.
- **Blocked sites.** DNS-over-HTTPS for downloads (on by default) and as a fallback for browser
  pages that fail to load.
- **Engine update.** More > Update engine installs the newest gallery-dl from PyPI, checks its
  SHA-256 and rolls back if it does not start.
- **Look.** Material 3 Expressive with a floating navigation bar, monochrome or wallpaper colors,
  light, dark and pure black.
