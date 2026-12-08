# Brief for the native app builders (iOS = Swift/SwiftUI, Android = Kotlin/Jetpack Compose)

Repository: `E:\Desktop\aram nun\برق` (git; do NOT commit or push — the lead does). There is NO Mac, NO Xcode,
NO JDK/Android SDK on this machine: your code is compiled only by GitHub Actions after the lead pushes. So write
conservative, well-known APIs, double-check every signature, imports and types, and keep the code simple.
Compiler errors cost a full cloud round trip — be meticulous.

## The contract
- `docs/ENGINE-SPEC.md` — content schema, the 7 step types (state/actions/goal), hints, progress rules,
  persistence, screens, audio, visual language, CI routes. Implement ALL of it.
- `tools/engine.py` — the reference engine. Your engine must give identical `isSolved` results.
- `tools/step_examples.json` — one example per step type. `content/index.json` and `content/journeys/*.json`
  (being written in parallel; at least J02.json will exist — design for the full schema, not for the files present).
- Product background (read quickly): `docs/foundation/docs/05-information-architecture.md`, `06-user-flows.md`,
  `07-screen-inventory.md`, `08-ux-ui.md`, `09-design-system.md`, `13-acceptance-criteria.md`, `17-safety-privacy.md`.
- Characters: `content/characters/<id>.png` (transparent). App icon assets are already generated (see below).

## Product rules that the UI must respect
Child mode is landscape only, playable without reading (every instruction is spoken; icons + colours + shapes;
big targets ≥ 56pt/dp). Mistakes show their effect and never punish (no red X, no buzzer, no lives, no timers,
no scores, no leaderboards). One clear goal per screen. Celebrations short (1–3 s) and skippable. No external
links, ads, purchases, accounts, network, analytics, camera or microphone. Parent area behind the parent gate.
Arabic RTL everywhere (layout direction RTL) EXCEPT the geometry of play boards (grids/paths keep screen
geometry; sequence index 0 is at the RIGHT as the spec says). Child-facing numbers in Arabic-Indic digits.
Design for a landscape PHONE first (≈ 844×390 pt / 891×411 dp — the height is small!) and scale up for tablets.

## Architecture (both platforms, same names where possible)
- `Content` models + loader (decode the whole schema; unknown keys ignored; tolerate missing optional fields).
- `Engine`: one state/apply/isSolved implementation per step type + `HintAdvisor` (spec §3) + path BFS.
- `Progress` (pure logic, unit-tested): level/game/journey states, spark/fragment/finale rules (spec §4).
- `Store`: the JSON state file with atomic write + .bak recovery (spec §5).
- `Speech` (system Arabic TTS) + `Tones` (generated PCM sine beeps; spec §1.7, §7).
- `SessionClock` (per-profile daily minutes, warning 2 min before the limit, goodbye at the limit).
- Screens of spec §6, with a small router; CI routes of spec §9 (launch args / deep link) incl. `demo` seeding.
- Reusable views: TokenView (emoji or shape + colour + label), BigButton, TopBar, HintButton, StepDots,
  CharacterImage, BarqGlow (dim/medium/strong by fragments 0–4 / 5–9 / 10–14), BarqBoard (14 pieces coloured
  by journey colour, lit when earned).
- One view per step type: BalanceView, PlaceView, SequenceView, PathView, ChooseView, TapView, ExperimentView.
  Drag & drop AND tap-tap (tap a token, then tap a destination) must both work everywhere.

## Unit tests (they run in CI — they are our proof)
1. Load every journey file in `content/` and, for every step of every level, replay `solution` through YOUR
   engine: graded steps must be unsolved at the start and solved at the end (exactly what tools/engine.py checks).
2. Progress rules: levels 1–4 → no spark; level 5 after 1–4 → one spark; replay → no new spark; 5 sparks →
   one fragment; 13 fragments → no finale; 14 → finale; two profiles never share progress.
3. Store: write → read round trip; a corrupt main file restores from .bak.

## Visual quality
This is a children's product: warm, soft, generous spacing, rounded cards (radius ~20), the journey colour as
the scene tint, the guide character beside the instruction, gentle spring animations (respect reduce-motion).
Palette and typography in spec §8. Use the system Arabic font. Make the world map feel like a path through
14 places (journey icon emoji + colour + state badge), not a list.
