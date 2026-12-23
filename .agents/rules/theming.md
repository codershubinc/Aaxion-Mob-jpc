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

## 3. UI Simplification, Branding & Artwork Discipline

- **Avoid Visual Clutter & Repetition:** Do not repeat server-name prefixes across every route/endpoint row; consolidate related routes (e.g., keep Fallback Tunnel inside the Endpoints & Routes list with a Settings icon button) and move infrequent manual URL / tunnel editing inputs into `GlassDialog` popups instead of permanently occupying screen height.
- **Custom Branding & Artwork Ratio:** Use Aaxion's custom dynamic `A` icon with cuts instead of generic stock icons, keep header branding contextual (`Aaxion`, `Aaxion Drive`, `Aaxion Music`), and apply the shared uniform artwork crop ratio across immersive views, track cards, and offline caches.
