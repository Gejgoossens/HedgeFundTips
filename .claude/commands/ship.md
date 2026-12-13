---
description: Final checks and open the PR for the current branch
---
1. Re-read the issue's acceptance criteria and confirm each one is met; list any that are not and stop if so.
2. Confirm the definition of done in `CLAUDE.md` (tests, spec/ADR updates, no unrequested permissions or dependencies, no personal data in the diff).
3. Run `./gradlew ktlintCheck detekt lint testDebugUnitTest assembleDebug` one last time.
4. Push the branch and open a PR using `.github/pull_request_template.md`, with `Closes #<n>` and every acceptance criterion ticked.
5. Post the PR link back on the issue.
