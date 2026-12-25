# Kazetsumi: design guide

UI rules for Kazetsumi. Material 3 Expressive throughout. Several Expressive APIs are still marked
`@ExperimentalMaterial3ExpressiveApi`, so library versions are pinned and upgrades are tested.

How the app works: [`architecture.md`](architecture.md).

## 1. Navigation

Floating navigation bar with four items, plus a FAB.

```
┌──────────────────────────────┐
│  [cover] [cover] [cover]     │
│  [cover] [cover] [cover]     │  content scrolls behind the bar, blurred
│ ╭──────────────────────────╮ │
│ │ Library Browse Downl. More│ │  floating pill bar, blur behind it
│ ╰──────────────────────────╯ │
└──────────────────────────────┘
```

| Tab | Icon (Material Symbols Rounded) | Content |
|---|---|---|
| Library | `collections_bookmark` | Downloaded and saved manga: "Reading" row, grid, categories, sort, new-chapter badges, Updates button |
| Browse | `explore` | Source picker (native sources from the source pack), Browser (WebView for other sites) |
| Downloads | `download`, with a count badge | Active queue (wavy progress, pause, resume, cancel, reorder) and history (finished, failed with reason and Retry) |
| More | `more_horiz` | Updates, supported sites, then one row per settings section (Appearance, Library, Downloads, Browse and sources, Network and browser, Backup, Statistics, Download engine, About), each on its own page |

- **FAB menu** (`FloatingActionButtonMenu`), icon `add_link`, on Library and Downloads:
  Paste URL, Open Browser, Import from file. Links shared from other apps open the same flow.
- The bar is a full pill, about 64 dp high, 16 dp from the bottom and side edges plus the system
  gesture inset.
- The bar slides away when scrolling down and returns when scrolling up.
- On tablets and in landscape the bar becomes a navigation rail.
- **Updates** is a page, not a tab: it opens from the Library header, with a count badge for new
  chapters not seen yet, and from More.
- **One page per manga**, wherever it is opened from. The header holds the cover, title, facts and
  one main button (Start or Continue reading); everything else is in the top bar or its menu.
- **Chapter rows**: tap reads (downloaded files first, else online), long press selects several (mark
  as read, save, delete), swipe marks as read or deletes the download, the icon
  shows the download state and starts, cancels or retries a download, and the menu holds the rest.
- **Save as PDF or CBZ** opens the system file picker: a file for one chapter or a merged volume, a
  folder for several files. Share is only for sending pages to another app.
- **No promotion of other apps.** "Send to Kazeko" replaces "Share pages" in the chapter menu only
  when Kazeko is installed; the app never asks to install it.

### Blur

- Compose's `Modifier.blur` only blurs the element itself, so the backdrop blur uses Haze
  (`dev.chrisbanes.haze`, Apache-2.0): `hazeSource` on the scrolling content, `hazeBlur` with a
  `HazeInput.Backdrop` on the bars (Haze 2.x API). The app currently uses Haze 1.7.3: `hazeSource` on the content and
  `hazeEffect` on the bar.
- Real blur on Android 12+; Android 8–11 gets a translucent scrim automatically.
- Use Haze's performance options on low-end devices.

## 2. Icons

- **Material Symbols Rounded**: outlined when inactive, filled when active, animated between the
  two.
- Import only the icons in use as vector drawables, not a full icon package, to keep the APK
  small.

## 3. Typography

- Font: **Google Sans Flex** (SIL Open Font License 1.1, no Reserved Font Name), as static
  Latin instances (`res/font/google_sans_flex_*.ttf`); licence text in
  `assets/licenses/GoogleSansFlex-OFL.txt`. The type scale is in `ui/theme/Type.kt`.
- Overall look: monochrome colors by default (Wallpaper is an option, plus
  Pure black), large bold tab titles (`ScreenHeader`), filled search fields, grouped settings
  blocks, corner steps 16/12/10 dp (`Corners`), plain-icon empty states, snackbars with Undo
  instead of toasts.
- Scale (M3 type scale):

| Use | Style |
|---|---|
| Screen title | `headlineLarge`, bold |
| Section title ("Downloading", "All") | `titleLarge` |
| Manga title under a cover | `titleSmall`, max 2 lines |
| Small info (chapter, language) | `labelMedium` |
| Key numbers ("3 active downloads", "12 new chapters") | Emphasized styles |

## 4. Spacing and sizes

- 4 dp grid. Allowed values: 4, 8, 12, 16, 24, 32.
- Screen margin 16 dp, section gap 24 dp, gap between covers 12 dp.
- Covers: aspect ratio 2:3, adaptive grid with a minimum of about 110 dp per column (3 columns on a
  phone).
- Touch targets at least 48 dp.
- No magic numbers in code: keep these values in one dimensions file.

## 5. Shapes

| Element | Shape |
|---|---|
| Covers | 12 dp corners |
| Dialogs, bottom sheets | 28 dp corners |
| Navigation bar | Full pill |
| Buttons | Pill, morphing slightly squarer when pressed |
| FAB | Expressive shape that morphs on press |
| Empty states, source icons, selection marks | `MaterialShapes` (Cookie, Clover, Sunny, Gem, Flower, ...) with morphing |

## 6. Color

- Monochrome is the default scheme; Wallpaper (dynamic color) is an option on Android 12+.
- Light, dark, and an AMOLED pure-black option.
- **Details page takes its accent from the manga cover** (palette extraction), applied to the
  header, buttons and indicators.
- "Vibrant" colors for the FAB and floating toolbars so the main action stands out.
- **No cards or banners with a light-blue or `primaryContainer`
  background**. Content stays plain, like list rows.

## 7. Expressive components

| Component | Where |
|---|---|
| `MaterialExpressiveTheme` | Whole app |
| `ShortNavigationBar` / navigation rail | Main navigation |
| `FloatingActionButtonMenu` | The "+" FAB |
| `HorizontalFloatingToolbar` | Reader controls |
| `SplitButtonLayout` | "Download" on the details page: main action plus options (format, chapter range) |
| `ButtonGroup`, toggle buttons | Sort (A–Z, latest), reader mode (paged, webtoon), download status filter |
| Hero carousel | Top of Browse (popular titles) |
| Large flexible top app bar | Title plus subtitle ("Library · 17 titles"), collapses on scroll |
| `LoadingIndicator`, `ContainedLoadingIndicator` | Loading lists and pages; inside buttons ("Loading chapters") |
| Pull to refresh with `LoadingIndicator` | Library (check new chapters), Browse (reload) |
| Wavy progress indicator | Download progress |
| Expressive slider | Parallel downloads, reader brightness |

## 8. Motion

General rules:
- Expressive motion scheme (spring based, slight bounce).
- Short: about 200–400 ms.
- Respect the system "remove animations" setting.
- Never animate on every progress tick in a way that causes recomposition storms.
- Test on a mid-range phone, not only a fast emulator.

Navigation bar:
- Icon switches from outlined to filled with an animation.
- Pill indicator expands from the center with a spring.
- Small press bounce on the icon.
- Per-tab animated icons: the download arrow drops onto its line, the compass needle turns, the
  book opens slightly.
- Count badge pops when it changes.
- Light haptic on tab change.

Screens:
- Shared element: the cover flies from the grid to the details page and back.
- The FAB expands into the paste-URL panel (container transform) and collapses back.
- Predictive back on Android 14+.

Loading:
- Shimmer placeholders the size of a cover, then the image cross-fades in.
- Expressive loading indicator for the next page and for pull to refresh.

Downloads:
- Wavy progress that settles flat when finished.
- Status icon morphs: download arrow to check mark on success, to an exclamation mark on failure,
  with a haptic.
- Swipe to cancel a queue item, with an Undo snackbar.
- Items move smoothly when the order changes (`animateItem`).

Library and lists:
- Smooth reordering when sort or filter changes.
- Long press enters multi-select: covers shrink a little, check marks appear, the action toolbar
  slides in.
- Filter chips morph when selected.

## 9. Empty and error states

- Every empty screen gets a large `MaterialShapes` shape with an icon, an emphasized line of text
  and one action ("Library is empty" with "Browse").
- Errors name the cause and offer one fix: "Blocked by your ISP" with "Turn on DoH", "Login
  required" with "Open in Browser", "Site changed" with "Update engine".
- "No chapters available" for licensed titles, never a blank list.

## 10. Accessibility

- Content descriptions on every icon-only button, with tooltips.
- Contrast checked in light, dark and AMOLED themes.
- Layouts work with large font sizes.
- Haptics can be turned off in settings.
