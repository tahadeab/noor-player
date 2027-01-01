# Design System

Current baseline is the v2.1.0 "Warm light on ink" theme in `ui/theme/` (Dark, AMOLED Black, Light, System, optional Dynamic colour) built on Material 3.

## Colour tokens
| Token | Value |
|---|---|
| Primary (amber) | `#E8A94B` |
| On primary | `#241703` |
| Secondary (mint) | `#7FD4C1` |
| Dark background (ink) | `#0B0D12` |
| Dark surface | `#111319` |
| Dark surface container | `#171A22` |
| Light background (warm paper) | `#F7F4EE` |
| Light surface | `#FFFDF8` |
| AMOLED background | `#000000` |

Accent presets: Amber (default), Violet, Cyan, Emerald, Rose, Sky. Legacy `MX*` colour aliases remain for source compatibility and are mapped to the new palette. Launcher icon: ink background with an amber rounded "N" monogram and a light spark (adaptive vector foreground/background plus generated legacy webp mipmaps).

## Typography
IBM Plex Sans Arabic (Arabic + Latin) bundled in `res/font/` (SIL OFL 1.1, `docs/fonts/`). Headlines are bold, body 14-16sp with generous line height for Arabic diacritics; labels use tighter weights for metadata.

## Shape & spacing
- Spacing scale: 4 / 8 / 12 / 16 / 24 / 32 dp.
- Shape tokens (`NoorShapes`): 6 dp small, 10 dp medium, 14 dp large, 20 dp extra-large, 28 dp sheets/dialogs.
- Cards use 18-22 dp radii, chips and action buttons are 12-16 dp pills/rounded rects, top-bar actions and transport controls are circular 40-48 dp.
- Touch targets minimum 48 dp; RTL uses `start`/`end` padding everywhere.

## Components
`NoorTopBar` (brand tile or nested-route Back arrow, large title, capsule search, Search + Settings + overflow; no Back arrow on top-level tabs; Settings hides Search/Settings/Vault actions), `NoorBottomBar` / `NoorNavigationRail` (floating rounded bar with pill indicator, hidden on Settings/Vault/Streams/FolderDetail/Player), `NoorMiniPlayerBar` (persistent floating audio bar above the bottom bar with thin LTR progress line, art, ellipsized title/artist, Play/Pause, Next and tap-to-expand), `NoorMediaCard`, `NoorThumbnail` (local video frame / embedded audio art, off-main-thread with in-memory LRU cache, gradient+icon fallback), `NoorSectionHeader`, `NoorEmptyState`, `NoorChip`, `NoorSearchField`, `NoorSwitchRow`, `NoorIconButton`, `NoorPlayButton`, `NoorBadge`.

## RTL / BiDi & number formatting (Phase 2)
- `util/Formatters.kt` is the single source for technical formatting: `formatDuration` (`MM:SS` / `H:MM:SS`), `formatFileSize` (`KB`/`MB`/`GB`), `qualityLabel` (`4K`, `2K`, `FHD`, `HD`, `SD`), `formatDimensions` (`width×height`) and `isolateLtr` Unicode LRI/PDI isolation (`\u2066…\u2069`). All use Western digits (`Locale.US`) under any locale, including Arabic.
- Media timelines and transport clusters are wrapped in `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr)` so time flows left-to-right and Rewind/Forward 10 use rounded icons (`Icons.Rounded.Replay10` left, `Icons.Rounded.Forward10` right) in every locale.
- Technical metadata (sizes, durations, dimensions, quality pills) is LTR-isolated so `14.9 MB`, `1080×2320` and `03:26 / 13:43` never flip inside Arabic sentences. Navigation chevrons use `Icons.AutoMirrored.*`.
- Resolution is shown as a compact quality pill on video meta rows (`Folder · 764.9 MB · FHD`) with exact dimensions in the Info dialog; duplicate gold count/resolution badges were removed.
- All user-visible strings exist in both `values/strings.xml` and `values-ar/strings.xml`; Arabic decoder label is `عتادي+ (موصى به)`.

## Screens redesigned in v2.1.0 / Phase 2
- Home: hero continue-watching card with real thumbnail, full-height top/bottom scrim, progress, ellipsized metadata and duration badge; poster cards; continue-listening list; two-column quick actions including section customisation.
- Videos: filter chips, thumbnail list rows with compact dark duration pill and `Folder · size · quality` meta line (no gold thumbnail badge), overflow menu.
- Library & Folders: section chips, folder grid with cover thumbnails, single `46 videos` subtitle (no duplicate gold count badge), auto-mirrored chevron, saved streams cards, favourites list, vault entry hero.
- Music: structured tabs `Tracks | Artists | Albums | Folders | Playlists` (no duplicate count label); track rows with rounded art, title, `Artist · Album` fallback, LTR duration and `⋮` overflow (Play next, Add to playlist, Toggle favorite, Track info); persistent `NoorMiniPlayerBar` across Home/Videos/Music/Library/FolderDetail; full-screen Now Playing with artwork-tinted gradient, large rounded cover, LTR seek bar, transport, shuffle/repeat, quick pills (Equalizer, synced LRC lyrics, Up Next queue, Favorite) and queue panel.
- Vault and Online Streams: hero unlock card, grouped cards, badges and tonal action buttons; LTR-isolated technical metadata.
- Settings: grouped cards, balanced theme selector (System full-width + Dark/AMOLED and Light/Dynamic two-column grid), accent selector, search, unified update card driven by `SettingsViewModel.updateManager`, about/backup cards; no Search/gear/Vault top-bar actions.
- Video player overlay: translucent vertical gradient scrims (no boxed frames), top bar (Back, ellipsized title `weight(1f)`, decoder badge `HW+`, CC, Equalizer, Study Notes shortcut, `⋮` overflow), LTR center transport with 3.5 s auto-hide while playing, LTR seek bar with thumbnail preview bubble, compact quick controls (Lock, Speed pill `1.0x`, Aspect/Fit, Rotate, Background audio, PiP) with ≥48 dp targets.
- Sheets and dialogs: theme-driven primary accent, glass scrims, rounded menus, synced lyrics panel.

## Phase 3 player additions
- Now Playing quick pills now scroll horizontally and include Skip Silence, A-B loop (OFF → Set B → A-B active) and Sleep Timer (remaining time LTR-isolated); Equalizer sheet upgraded to 10 ISO bands (31 Hz–16 kHz) with the same presets and ±12 dB sliders.
- Video player overflow menu adds Skip silence, A-B loop and Sleep timer entries; the sleep timer opens `SleepTimerSheet` (Off, End of track, 5/10/15/30/45/60 minutes) with the active countdown shown in the pill/header.
- Settings decoder list includes FFmpeg (software) with an explicit "not bundled; falls back to software MediaCodec" description when the optional extension is absent.

## Motion
Short (150-250 ms) eased transitions; no decorative motion that blocks playback controls. Player controls fade automatically and respect system "remove animations".

## Accessibility
WCAG AA contrast for text/icons, content descriptions on all icon buttons (EN/AR), semantic headings, minimum 48 dp targets, no color-only status signals.
