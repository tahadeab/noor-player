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
`NoorTopBar` (brand tile, large title, circular tonal actions, capsule search, rounded dropdown), `NoorBottomBar` / `NoorNavigationRail` (floating rounded bar with pill indicator), `NoorMediaCard`, `NoorThumbnail` (local video frame / embedded audio art, off-main-thread with in-memory LRU cache, gradient+icon fallback), `NoorSectionHeader`, `NoorEmptyState`, `NoorChip`, `NoorSearchField`, `NoorSwitchRow`, `NoorIconButton`, `NoorPlayButton`, `NoorBadge`.

## Screens redesigned in v2.1.0
- Home: hero continue-watching card with real thumbnail, scrim, progress and badge; poster cards; continue-listening list; two-column quick actions including section customisation.
- Videos: filter chips, thumbnail list rows with resolution/duration/progress badges and overflow menu.
- Library: section chips, folder grid with cover thumbnails, saved streams cards, favourites list, vault entry hero.
- Music: track rows with artwork, floating mini player, full Now Playing screen with gradient backdrop, synced lyrics panel and transport controls.
- Vault and Online Streams: hero unlock card, grouped cards, badges and tonal action buttons.
- Settings: grouped cards, theme swatches, accent selector, search, about/backup cards.
- Video player overlay and sheets: theme-driven primary accent, glass scrims, rounded menus and sheets.

## Motion
Short (150-250 ms) eased transitions; no decorative motion that blocks playback controls. Player controls fade automatically and respect system "remove animations".

## Accessibility
WCAG AA contrast for text/icons, content descriptions on all icon buttons (EN/AR), semantic headings, minimum 48 dp targets, no color-only status signals.
