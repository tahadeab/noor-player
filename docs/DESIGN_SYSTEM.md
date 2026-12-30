# Design System

Current baseline is the v1.4.0 "calm" theme in `ui/theme/` (3 modes: Dark, AMOLED Black, Light), built on Material 3 with 3-space indentation conventions in older files and 4-space in newer files.

## Target Noor Design System (M2)
A single coherent system, implemented as reusable `Noor*` components.

### Color tokens
| Token | Value |
|---|---|
| Primary | `#6C5CE7` |
| Secondary | `#22D3EE` |
| Dark background | `#0B0C10` |
| Dark surface | `#16181F` |
| Light background | `#F7F8FC` |
| AMOLED background | `#000000` |

Themes: System, Dark, AMOLED, Light, plus optional Dynamic color (Android 12+) and custom accent. Semantic error/tertiary colors follow Material 3 defaults unless overridden for contrast.

### Typography
Open-licensed fonts bundled in `res/font/`: IBM Plex Sans Arabic (Arabic + Latin) with Inter as Latin alternative; all text styles support Arabic shaping and mixed RTL/LTR runs. Base body 14–15sp, titles 18–22sp, line height generous for Arabic diacritics.

### Shape & spacing
- Spacing scale: 4 / 8 / 12 / 16 / 24 / 32 dp.
- Corner radii: 12 dp controls, 16 dp cards, 24 dp sheets/dialogs.
- Touch targets minimum 48 dp; RTL uses `start`/`end` padding everywhere.

### Components (planned)
`NoorTopBar`, `NoorBottomBar`, `NoorNavigationRail`, `NoorMediaCard`, `NoorListTile`, `NoorSectionHeader`, `NoorChip`, `NoorSearchField`, `NoorEmptyState`, `NoorDialog`, `NoorIconButton`, `NoorSlider`, `NoorSwitchRow`.

### Motion
Short (150–250 ms) eased transitions; no decorative motion that blocks playback controls. Player controls fade automatically and respect system "remove animations".

### Accessibility
WCAG AA contrast for text/icons, content descriptions on all icon buttons (EN/AR), semantic headings, minimum 48 dp targets, no color-only status signals.
