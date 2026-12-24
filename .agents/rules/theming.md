---
description: AaxionMob Obsidian Flagship theming, tokens, design system components, and UI compactness rules.
---

# AaxionMob UI & Theming Guardrails

All UI components added or modified in `AaxionMob` **must** strictly follow the **Aaxion Obsidian Flagship Design System** defined in `ui/theme/` and `ui/designsystem/`. Do **not** invent ad-hoc button styles, menu backgrounds, dialog shapes, hardcoded colors, hardcoded corner radii, or scattered magic spacing literals.

---

## 1. Mandatory Theme Tokens (`ui/theme/`)

- **Background Canvas (`Color.kt`):** Always use `AaxionBg` (`#000000` AMOLED true black) or `AmoledGlassBackground` — zero white flashes on navigation transitions or back presses.
- **Surfaces (`Color.kt`):**
  - Primary cards & containers: `Surface1` or `GlassBrushes.glassSurface(...)`
  - Interactive pills, inputs, icon buttons, popup menus: `Surface2` / `GlassBrushes.elevatedPopupSurface(...)`
  - Modals / bottom sheets: `SurfaceSheetSolid`, `SurfaceModalOled`, `Surface3`
- **Borders & Dividers:** Always use `GlassBrushes.specularBorder(...)` for raised surfaces and `GlassHairline` / `GlassDividerSubtle` for hairlines and dividers.
- **Active Accent Color (`Theme.kt`):**
  - Always read **`LocalAccentColor.current`** (or `AaxionTheme.accent`) for buttons, active toggles, sliders, chips, progress bars, and menu highlights.
  - **Artwork Palette Rule:** `ArtworkColorExtractor` palettes are strictly for decorative ambient background auras and vinyl glow rings — **never** on interactive buttons, menus, dialogs, or transport controls.
- **Semantic Status Colors:** Use `AaxionSuccess` (`AccentEmerald`), `AaxionWarning` (`AccentAmber`), `AaxionDanger`, `ImdbGold`, `MediaRatingGold`, `BadgePurpleText`, `InfoBlueSoft`, `SuccessGreenSoft`.
- **No Magic Literals Outside `ui/theme/`:**
  - **NEVER** hardcode `Color(0x...)` inside `feature/` or `ui/designsystem/` (define semantic tokens in `ui/theme/Color.kt`).
  - **NEVER** hardcode `RoundedCornerShape(X.dp)` literals (except `CircleShape` / `50`); use `CornerRadius*` constants from `ui/theme/Shape.kt` (`CornerRadiusMicro`, `CornerRadiusSmall`, `CornerRadiusChip`, `CornerRadiusPill`, `CornerRadiusMedium`, `CornerRadiusCard`, `CornerRadiusModal`, etc.).
  - **Tokenize Screen Spacing:** Group repeated paddings, gaps, borders, and compact control sizes into a screen/module spacing object (e.g., `NetworkSpacing`) rather than scattering magic `dp` literals.
- **Typography (`Type.kt`):** `ModernSans` for UI titles/labels (`TextPrimary`, `TextSlateLight`, `TextSecondary`, `TextTertiary`); `JetBrainsMono` (`MonoSmall`, `MonoMedium`, `CodeStyle`, `fontFeatureSettings = "tnum"`) for telemetry, timestamps, URLs, and badges.

---

## 2. Mandatory Design System Components (`ui/designsystem/`)

| UI Element | Required Component / Pattern | Forbidden Pattern |
|---|---|---|
| **Buttons** | `AaxionButton(variant = PRIMARY/SECONDARY/TONAL/GHOST/DANGER/SUCCESS, size = SM/MD/LG)` or `GlassButton` | Raw `Button`, `TextButton`, or ad-hoc styled `Row`/`Box` buttons |
| **Icon Buttons** | `AaxionIconButton(...)` or `GlassPillIconButton(...)` | Ad-hoc `CircleShape` / custom bordered icon boxes |
| **Popup Menus** | `GlassContextMenu(...)` + `GlassMenuDivider()` | Raw `DropdownMenu(containerColor = ...)` or `HorizontalDivider` |
| **Cards & Sections** | `GlassCard(...)`, `ActionSectionCard`, or `InsetGroupedGlassCard(...)` | Plain `Card` / `Surface` with arbitrary alpha colors |
| **Dialogs** | `GlassDialog(...)` with `AaxionButton` actions | Raw `AlertDialog(...)` |
| **Bottom Sheets** | `GlassModalBottomSheet(...)` | Unstyled `ModalBottomSheet` |

---

## 3. Popups, Options Menus & Submenus (`Obsidian Flagship` Pattern)

### 3.1 Popups, Player Overlays & Nested Spec Lists
- **Opaque OLED Modal Surface:** Never rely on translucent gradients (`GlassBrushes.elevatedPopupSurface` starts at `10%` alpha over live frames) for popups or dialogs floating over video/artwork. Always use opaque **`SurfaceModalOled`** with `CornerRadiusModal` (or `CornerRadiusMedium` for compact popups) and **`GlassBrushes.modalTopLitBorder()`** (or `GlassBrushes.specularBorder(accentColor)` for active callouts).
- **Standard Popup Header:** Use a `28.dp` tinted icon badge (`CornerRadiusSmall`, `accentColor.copy(alpha = 0.14f)` bg + `0.35f` border), `TextPrimary` `ModernSans` SemiBold title, and `AaxionIconButton(variant = AaxionButtonVariant.SECONDARY, size = 28.dp)` for closing (never raw `Color.White` close buttons).
- **Mutual Exclusion:** Anchored top-bar `Popup`s must close any open sibling popup when toggled so overlays never overlap.
- **Spec Lists Instead of Mini-Boxes:** Group key-value metadata/telemetry rows inside **`InsetGroupedGlassCard(cornerRadius = CornerRadiusMedium, backgroundColor = GlassSurfaceTint)`** separated by **`InsetGlassDivider(startIndent = 12.dp)`** (`ModernSans` `TextSecondary` labels, `JetBrainsMono` `TextPrimary`/`TextSlateLight` values). Wrap tag/codec pills in **`FlowRow`** so narrow screens never clip horizontally.
- **Space-Aware Drawer/Sheet Cards:** In constrained side drawers/sheets (e.g., player movie/episode sheets), use compact responsive cards (`GridCells.Adaptive(minSize = 230.dp)` compact poster rows) rather than oversized full-bleed posters.

### 3.2 How to Build Options Menus & Context Menus
- **Lightweight Anchor Menus:** Always use **`GlassContextMenu(...)`** + **`GlassMenuDivider()`** (`Surface2` + `GlassBrushes.specularBorder(...)` + `CornerRadiusPill`). Never use raw Material3 `DropdownMenu`.
- **Rich Action / Options Sheets (`FileActionModal`, `MusicTrackContextMenu`):**
  - Wrap inside `GlassModalBottomSheet` / `SurfaceModalOled` + `GlassBrushes.modalTopLitBorder()` + `CornerRadiusModal`.
  - Group menu actions inside **`InsetGroupedGlassCard`** separated by **`InsetGlassDivider`** (`startIndent = HorizontalPadding` / `54.dp`), with a tinted `CornerRadiusSmall` icon badge (`accentColor.copy(alpha = 0.14f)`), `TextPrimary` `ModernSans` title, optional `TextSecondary` subtitle, and trailing chevron/state pill.
  - Render primary/quick actions and action grids using **`AaxionButton(variant = ..., size = SM/MD)`** — never bespoke clickable boxes.

### 3.3 How to Build Expandable Submenus (`ImdbMetadataSubmenu`, `WatchLibrarySubmenu`)
- **Trigger Row:** Place inside the parent `InsetGroupedGlassCard` with leading semantic icon, title, live `JetBrainsMono` status pill (e.g., `"IN LIBRARY"`, `"CUSTOM"`, delay value), and trailing `ExpandLess`/`ExpandMore` chevron.
- **Inline Accordion vs. Focused Form Dialog:** Expand simple toggles/steppers/quick actions inline beneath an `InsetGlassDivider` using `AnimatedVisibility` inside the same grouped card; open a **`GlassDialog`** (with `AaxionButton` footer actions) when multi-field text editing is required (e.g., custom IMDb ID, manual server/tunnel URL).
- **Submenu Body:** Use `GlassSurfaceTint` / `Surface2` fields, `FlowRow` for option chips, `InsetGlassDivider` between subsections, and `AaxionButton(size = SM)` for apply/reset/scrobble actions.

---

## 4. UI Simplification, Branding & Artwork Discipline

- **Avoid Visual Clutter & Repetition:** Do not repeat server-name prefixes across every route/endpoint row; consolidate related routes (e.g., keep Fallback Tunnel inside the Endpoints & Routes list with a Settings icon button) and move infrequent manual URL / tunnel editing inputs into `GlassDialog` popups instead of permanently occupying screen height.
- **Custom Branding & Artwork Ratio:** Use Aaxion's custom dynamic `A` icon with cuts instead of generic stock icons, keep header branding contextual (`Aaxion`, `Aaxion Drive`, `Aaxion Music`), and apply the shared uniform artwork crop ratio across immersive views, track cards, and offline caches.
