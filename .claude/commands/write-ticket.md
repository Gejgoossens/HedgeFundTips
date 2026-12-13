---
description: Turn a rough idea into a well-formed issue
argument-hint: "<rough idea>"
---
Turn this idea into a GitHub issue: $ARGUMENTS

- Check `docs/spec.md` first; if the idea changes the spec, say so in the issue.
- Use the matching issue form's sections: Goal, Acceptance criteria (checkable, 3 to 7 items), Out of scope, Notes for the implementer (spec sections, ADRs, files).
- If it would take more than one small PR, split it into several issues and link them.
- Labels: one `type:*`, one `area:*`, one `priority:*`. Use `agent:ready` only if nothing is left to decide; otherwise `needs:spec`.
- Show the draft and wait for approval before creating it.
