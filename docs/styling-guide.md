# Speakr for Android design and styling guide

This guide is the single source of truth for visual styling, layout geometry, and component hierarchy across every screen in Speakr for Android. Every UI element must use the shared tokens in `ui/look/SpeakrTokens.kt`, theme shapes in `ui/look/SpeakrTheme.kt`, and canonical composables in `ui/look/SpeakrComponents.kt` rather than ad-hoc padding, custom corner radii, or one-off button styles.

## 1. Design modes: Classic vs. Material

Both modes share identical layout geometry, spacing, and component heights so switching styles never causes layout jumps. They differ only in surface treatment, corner radius, typography rhythm, and color derivation.

| Property | Classic | Material (Material You / M3) |
| :--- | :--- | :--- |
| Background | Neutral flat canvas (`#F4F8F9` light / `#1B1B1B` dark) | Seed-tinted tonal canvas (or Android 12+ wallpaper Dynamic Color) |
| Primary card (`SpeakrCard`) | Flat `surface` + `1 dp` `outlineVariant` border, `0 dp` tonal elevation | Borderless `surfaceContainerLow`, `2 dp` tonal elevation |
| Card corner radius (`speakrLook.cardRadius`) | `12 dp` | `20 dp` |
| Control and field radius (`speakrLook.fieldRadius`) | `10 dp` | `14 dp` |
| Pill, action, and badge radius | `999 dp` (full pill) | `999 dp` (full pill) |
| Navigation rail and bar background | `background` | `surfaceContainerLow` |
| Typography | `ClassicTypography` | `MaterialExpressiveTypography` |

## 2. Spacing, sizing, and rhythm tokens (`SpeakrTokens`)

All margins, gaps, and control heights use a strict `4 dp` scale:

| Token | Value | Use |
| :--- | :--- | :--- |
| `SpaceXs` | `4 dp` | Tight icon-to-label gaps, inline badge padding, leading icon bar padding |
| `SpaceSm` | `8 dp` | Spacing between adjacent chips, action buttons, and form fields |
| `SpaceMd` | `12 dp` | Card internal vertical rhythm and compact pane padding |
| `SpaceLg` | `16 dp` | Standard screen horizontal padding, card padding, and section gaps |
| `SpaceXl` | `24 dp` | Major layout separation, empty states, and onboarding blocks |
| `TopBarHeight` | `64 dp` | Fixed height for every screen header (below the status bar) |
| `HeaderActionHeight` | `36 dp` | Fixed height for header and section action pills |
| `ButtonHeight` | `40 dp` | Standard primary, tonal, outlined, and destructive buttons |
| `IconBtnSize` | `40 dp` | Standard header and toolbar icon button touch target |
| `IconSm` / `IconMd` / `IconLg` | `16 dp` / `18 dp` / `22 dp` | Chip/pill icons (`16 dp`), selector/toolbar icons (`18 dp`), nav/header icons (`22 dp`) |

## 3. Screen headers (`SpeakrTopBar`)

Every top-level screen and detail pane uses a fixed `64 dp` height (`SpeakrTokens.TopBarHeight`) on `MaterialTheme.colorScheme.surface`, followed immediately by a `1 dp` `HorizontalDivider(color = outlineVariant)`.

- **Top-level screens (`Record`, `Ambrose`, `Settings`)**: Use `SpeakrTopBar` with `titleLarge` (`maxLines = 1`, ellipsis) and an optional single-line `bodySmall` subtitle.
- **Detail view (`RecordingDetailPane`)**: Uses `SpeakrTopBar(..., compactTitle = true)` with `titleMedium` (`maxLines = 1`, ellipsis) and single-line metadata subtitle (`YYYY-MM-DD · duration · folder`).
- **Recordings search bar (`RecordingsListPane`)**: Locked to the exact same `64 dp` height on `surface` + `1 dp` bottom divider, with a `44 dp` full-pill search input, so the bottom divider forms one unbroken horizontal line across both panes on unfolded foldables and tablets.
- **Contextual multi-select bar**: Locked to the exact same `64 dp` height on `primaryContainer` + `1 dp` bottom divider so entering or leaving selection never shifts the list vertically.
- **Horizontal padding**: `start = 16.dp` when there is no leading icon button, `start = 4.dp` when a leading `Back` or `SidebarToggleButton` icon is present, and `end = 12.dp`.

## 4. Button hierarchy

Interactive buttons must follow one of five canonical styles:

1. **Header and section action pill (`SpeakrActionPill`)**: Fixed `36 dp` height (or `30 dp` compact variant inside editor toolbars), full pill (`999 dp`), `16 dp` icon + `labelMedium` label. Inactive state uses `surfaceContainerLow` + `1 dp` `outlineVariant` border; active or emphasized state uses `primaryContainer` + `1 dp` `primary (45%)` border. Used for `Import`, `Filters`, `Regenerate` / `Generate`, `Auto-ID with AI`, `New`, `Attach file`, and `Preview` / `Edit`.
2. **Primary button (`Button`)**: Standard filled Material 3 button (`primary` container, `onPrimary` content) for primary form submissions (`Save`, `Continue`, `Sign in`, `Stop & Save`, `Apply Filters`).
3. **Secondary outlined button (`OutlinedButton`)**: Used for secondary modal actions (`Cancel`, `Re-transcribe`, `Sign out`) alongside a primary CTA.
4. **Text action (`TextButton`)**: Used for low-emphasis actions (`Cancel`, `Reset all`, `Clear done`, `Clear failed`, `Done`).
5. **Icon button (`IconButton`)**: `40 dp` touch target (`onSurfaceVariant` default, `primary` when toggled active, `speakrLook.palette.danger` for destructive delete/revoke).

## 5. Cards, containers, and section labels

- **Section labels (`SectionLabel`)**: `labelSmall` (`11 sp`, SemiBold, uppercase, `0.6 sp` letter spacing, `onSurfaceVariant`), with `8 dp` to `10 dp` below before content.
- **Primary cards (`SpeakrCard`)**: Default padding `16 dp` (compact panels and sidebars `14 dp`). Never nest a bordered `SpeakrCard` inside another bordered `SpeakrCard`; use `surfaceContainerLow` inset surfaces with `speakrLook.fieldShape`.
- **Empty states (`EmptyStateView`)**: Centered `56 dp` tonal icon box (`16 dp` radius), `titleMedium` title, `bodyMedium` subtitle, and optional primary CTA.

## 6. Form fields, pickers, and chips

- **Text fields (`OutlinedTextField`)**: Always set `shape = speakrLook.fieldShape` (`10 dp` Classic / `14 dp` Material).
- **Selector rows (`SpeakrSelectorRow`)**: Single canonical clickable row for dropdown and dialog pickers (Folder, Spoken language, Default transcription language, AI output language). Minimum `48 dp` height, `speakrLook.fieldShape`, `surfaceContainerLow` fill, `1 dp` `outlineVariant` border, `18 dp` leading icon, `labelSmall` caption + `bodyMedium` value, and `18 dp` `ExpandMore` chevron.
- **Segmented controls (`SingleChoiceSegmentedButtonRow`)**: Used for mutually exclusive 2 to 3 choice sets (Style, Theme, Organize sub-tabs, Share tab, Speaker count mode).
- **Scrollable chip and tab rows (`HorizontalScrollFadeRow`)**: Every horizontally scrolling strip (Recordings filter chips, Detail tab bar, Transcript toolbar, Rich Markdown formatting toolbar) must wrap in `HorizontalScrollFadeRow` with matching `fadeColor` so off-screen items display a subtle fade and tappable scroll chevrons.
- **Pills**: Use `StatusPill`, `SpeakerPill`, and `TagPill` from `SpeakrComponents.kt`.

## 7. Navigation shell and two-pane sidebars

- **Navigation rail** (unfolded foldables and tablets): Speakr apricot mark (`40 dp` rounded square) at top + the four destinations (`Recordings`, `Record`, `Ambrose`, `Settings`), with badges for active recording and pending uploads.
- **Navigation bar** (phones and folded cover screens): Four destinations matching the rail. Automatically hides when the soft keyboard is visible or inside full-screen recording detail, and clears any compact detail selection when switching tabs or folding from two-pane mode.
- **Collapsible sidebars (`CollapsibleTwoPaneLayout`)**: GPU-translated `graphicsLayer` slide (`220 ms`, `FastOutSlowInEasing`) to avoid mid-animation detail reflow. Navigation sidebars (`Recordings`, `Settings`) dock on `SidebarSide.START`; inspector panels (`Ambrose` Filters) dock on `SidebarSide.END` and start collapsed.

## 8. Editors, audio player, and sheets

- **Rich Markdown editor (`RichMarkdownEditor`)**: Shared across Live Meeting Notes, Personal Notes, and Summary Edit. Uses `speakrLook.cardShape`, `HorizontalScrollFadeRow`, `SpeakrActionPill` (`Preview` / `Edit`), initial cursor at `TextRange(0)`, full-screen dialog expansion, and `.imePadding()`.
- **Audio player (`AudioPlayerCard` / `CompactInlineAudioStrip`)**: Automatically collapses to a compact single-line strip whenever `WindowInsets.ime` is visible so writing panes keep full vertical space.
- **Modal bottom sheets**: Use `SpeakrSheetHeader` (`titleLarge` title + optional trailing `TextButton`), `20 dp` horizontal padding, and `12 dp` vertical spacing.
- **Overflow and picker menus (`DropdownMenu`)**: Group multi-action menus by intent with `HorizontalDivider(outlineVariant)` between groups (e.g. Status & Triage -> Organize & Title -> Transcript & Processing -> Destructive), always isolating destructive actions at the bottom. Separate reset/all options (`All folders`, `Unfiled`, `All tags`) from user items with a divider, and mark the active selection with a trailing primary `Check` icon.
