# BARQ — instructions for Claude Code

This is a product design draft, NOT a production-ready Unity project. Read docs/01-product-vision.md, docs/02-prd.md, docs/10-game-design.md, docs/13-acceptance-criteria.md, docs/14-claude-handoff.md and docs/16-decisions.md before coding. The original source is immutable under source/. data/catalog.json contains 70 games / 350 level descriptions, not complete executable fixtures. data/approval-register.csv controls status: idea_approved is NOT release approval; review and proposed are NOT approved. No content is production-ready by default. Do not invent final approvals.

First report gaps and decisions. For an approved vertical slice, use Unity 6 / URP / C# for iPhone/iPad, subject to owner confirmation of exact versions. Start with J02G01 after level and art approval. Write deterministic fixtures, touch/alternate controls, Arabic audio/RTL, local persistence, unique reward IDs, tests and evidence. Keep child data out of logs. Never claim device tests unless performed. Respect the original character references. Do not build all 70 games before review. Preserve user control, child privacy and no advertising.

For each release: build/version, device tests, per-game screenshot and short recording, editable source, operating instructions, linked test evidence. Update approvals only with explicit author decision.
