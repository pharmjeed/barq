# Brief for content authors (one author per pair of journeys)

Repository: `E:\Desktop\aram nun\برق` (git; do NOT commit or push — the lead does).
Goal: turn the foundation pack's level descriptions into playable, deterministic level fixtures for the
native apps, following `docs/ENGINE-SPEC.md` exactly.

## Read first
1. `docs/ENGINE-SPEC.md` (the contract — every field you write must exist there).
2. `tools/step_examples.json` (one worked example per step type; copy their style).
3. `docs/foundation/data/catalog.json` — your journeys and games: `mechanic`, `skill`, `levels[].description`,
   `status`, `source_status`, `origin`. These are the source of truth for WHAT each level asks.
4. `docs/foundation/data/approval-register.csv` — `idea_status` → the game's `ideaStatus` (copy, never upgrade).
5. `docs/foundation/docs/10-game-design.md`, `08-ux-ui.md`, `11-learning-framework.md`, `17-safety-privacy.md`.
6. For original games (J01–J07) also the original wording in `docs/foundation/source/games-text.txt`.

## What to write
One file per journey: `content/journeys/Jxx.json`, shaped as in ENGINE-SPEC §1.2, with exactly 5 games ×
5 levels. Journey header values (title, guides, color, icon) are given in your task. `story`: 2–3 short
sentences that connect the journey to Barq's lost light (it is a proposal; keep the pack's story idea).
`skillSummary`: the journey goal from catalog.json. Game `summary`: one sentence from `mechanic`.

For every level:
- `source`: the pack's level description, verbatim.
- `title`: a 2–4 word Arabic title (for original games use the title in the description when there is one,
  e.g. «اصنع مثلها»).
- `steps`: 1–3 steps modelling the description as faithfully as the 7 step types allow. Prefer the type that
  lets the child DO the action (drag/order/tap/run) over a multiple-choice question. Use `choose` with
  `graded:false` for «توقّع ثم اختبر» moments, followed by the step that tests it.
- When the engine cannot express the description literally, approximate the same skill and add a level field
  `"adaptation": "<one Arabic sentence: what differs from the source and why>"`.
- `success`: one short Arabic sentence describing the visible effect (what changed in the world).
- `fixtureStatus`: "draft".

Per step: `say` (≤ 2 short sentences, MSA, the child cannot read — it is spoken; add tashkeel on words whose
pronunciation matters, always in letter/sound games), 2 `hints` (first points to the evidence, second narrows
the move — never «خطأ» or blame), `solution` (a correct action list; the validator replays it), and only the
fields of that type. Use emoji tokens that exist on both iOS and Android (common Unicode ≤ 13). Colours as
#RRGGBB. Child-facing digits in Arabic-Indic. Levels grow in difficulty L01→L05 as the descriptions do.
Keep boards small enough for a landscape phone: grid ≤ 6 columns × 4 rows, ≤ 8 tray tokens, sequence ≤ 6,
path ≤ 6×5, ≤ 4 options.

Safety & pedagogy (binding): mistakes reveal the effect and never punish; no timers or speed; accept every
solution that meets the condition (add more `orders`, use tag matchers rather than single ids when several
tokens are valid); no dangerous real-world instructions (road scenes = stop and ask a known adult; no heat,
electricity or small objects); emotions are never read from faces — the character says how it feels, and
«أحتاج أن أسأل» is a valid choice; no comparing children; no reading required to play.

## Check before you finish
Run `python -I tools/engine.py Jxx Jyy` (only your journeys) until it prints `errors 0`, then reply with:
the two file paths, a count of steps per type, and every level where you added an `adaptation` (one line each).
Do not edit any other file.
