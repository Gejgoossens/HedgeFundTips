---
description: Pick the next agent:ready issue and implement it end to end
argument-hint: "[issue number, optional]"
---
1. If an issue number was given ($ARGUMENTS), use it. Otherwise run `gh issue list --label agent:ready --state open --search "sort:created-asc"` and take the oldest one with the highest priority label (`priority:p1` first).
2. Read the issue, `CLAUDE.md`, `docs/spec.md` and the ADRs it touches. If anything is unclear, comment on the issue with your question, add `needs:human`, and stop.
3. Create branch `<type>/<number>-<slug>` from an up-to-date `main`.
4. Implement in small commits. Write unit tests for domain and data logic.
5. Run `./gradlew ktlintCheck detekt lint testDebugUnitTest assembleDebug` and fix failures.
6. Then run /ship.
