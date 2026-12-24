# AaxionMob — Agent Instructions (`AGENT.md`)

All AI coding agents working in this repository **must** read and follow the rules in **`.agents/`** before designing, writing, or modifying any code.

## Binding Project Rules (`.agents/`)

Read these files in order at the start of any task:

1. **[`.agents/RULE.md`](.agents/RULE.md)** — Master project guardrails covering Obsidian Flagship UI rules, responsive mobile/tablet UX, package boundaries, playback telemetry, and Git conventions.
2. **[`.agents/rules/theming.md`](.agents/rules/theming.md)** — Obsidian Flagship theme tokens (`AaxionBg`, `Surface1`/`Surface2`/`SurfaceModalOled`, `CornerRadius*`, `ModernSans`/`JetBrainsMono`, `LocalAccentColor`), reusable design-system components (`AaxionButton`, `AaxionIconButton`, `InsetGroupedGlassCard`, `InsetGlassDivider`, `GlassContextMenu`, `GlassDialog`, `GlassModalBottomSheet`), and strict rules for **popups, options menus, and expandable submenus**.
3. **[`.agents/rules/architecture-and-state.md`](.agents/rules/architecture-and-state.md)** — Strict `core/` vs `feature/` separation, shared in-memory `StateFlow` singletons, responsive layout adaptation, and screen modularization.
4. **[`.agents/rules/networking-and-telemetry.md`](.agents/rules/networking-and-telemetry.md)** — `ServerHandler` LAN/tunnel route priority, URL/token safety (never persist `?tkn=` or host URLs), offline music cache, elapsed playback telemetry, and lightweight chunked REST/WS sync.

> **Ignore Scratch / Plan / Todo Files:** Do **not** treat temporary todo lists, update logs, or plan scratchpads (`*todo*`, `*plan*`, `*update*`, `.agents/scratch/`, `.agents/tmp/`) as active project rules; only `.agents/RULE.md` and `.agents/rules/*.md` are authoritative.

## Mandatory Pre-Completion Audit

Before finishing any code or UI task, run:

```bash
rg -n "Color\(0x|RoundedCornerShape\([0-9]|DropdownMenu\(" app/src/main/java --glob '!**/ui/theme/**' --glob '!**/ui/designsystem/**'
./gradlew testDebugUnitTest assembleDebug
```
