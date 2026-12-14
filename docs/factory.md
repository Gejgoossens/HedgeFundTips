# How work flows in this repo

1. **Idea → ticket.** Write an issue with a form (or run `/write-ticket` in Claude Code). New issues start as `needs:spec`.
2. **Ready.** When the acceptance criteria are clear, swap `needs:spec` for `agent:ready`.
3. **Agent builds.** The `agent:ready` label triggers the Claude agent workflow, which branches, implements, tests and opens a PR that closes the issue. Locally, `/pick-ticket` does the same.
4. **Checks.** CI runs ktlint, detekt, lint, unit tests and a debug build and attaches the debug APK to the run. The Claude review workflow checks the PR against the issue, `CLAUDE.md` and the spec.
5. **Human gate.** Download the APK from the PR's CI run, install it on the phone, try it, then merge. Ask for changes by commenting `@claude ...` on the PR.
6. **Phone update.** Every merge to `main` builds a debug APK and publishes it as a normal (latest) GitHub release `preview-<n>`; Obtainium on the phone installs it with default settings. Pushes to the `preview` branch publish pre-releases (Obtainium only sees those with "Include prereleases" on).
7. **Release.** Tag `vX.Y.Z` on main. The release workflow builds a signed APK onto GitHub Releases; Obtainium on the phone updates from there. Note: the main builds are debug-signed and the tagged ones release-signed, and Android refuses an update across keys. A later main build also takes the "latest" flag back from a tag, so before the first tag both must be signed with the same key.

The episode data pipeline is separate from this flow: a scheduled workflow writes episode JSON to the `data` branch (ADR 0003). It never touches `main`, so branch protection and the PR flow stay as they are.

All Claude runs (agent, review, pipeline) use the owner's Claude subscription through `CLAUDE_CODE_OAUTH_TOKEN`, so they count against account usage, not an API bill.

## Who does what

You talk to one agent: the **orchestrator** (Claude in the project chat, or a Claude Code session in this repo). It decides when to hand work to specialist subagents defined in `.claude/agents/`: `planner`, `android-implementer`, `test-writer`, `reviewer` and `ticket-writer`. The rules are in `CLAUDE.md` under "Orchestration". Product and design decisions are made in a separate chat and written into `docs/`, so build runs only need the issue and the repo.

## Labels

| Label | Meaning |
| --- | --- |
| `type:feature` / `type:bug` / `type:chore` | Kind of work |
| `area:episodes` | Episode sync, storage and notification in the app |
| `area:pipeline` | The Actions job that turns show notes into episode JSON |
| `area:portfolio` | Positions, manual entry, Saxo import, portfolio maths |
| `area:market` | `MarketDataSource`, Yahoo Finance, FX, price cache |
| `area:insights` | View changes, sector signals, alerts, track record |
| `area:ui` | Screens, navigation, design system, widget |
| `area:infra` | Build, CI, release |
| `priority:p1` / `priority:p2` / `priority:p3` | p1 = needed for the next version |
| `needs:spec` | Not ready: acceptance criteria unclear |
| `agent:ready` | Ready for an agent; adding it starts the agent |
| `needs:human` | Agent is blocked on a question, a file from the owner, or a test on the phone |

An issue with no `needs:spec` and no `agent:ready` is specced but waiting on the issues it depends on. Add `agent:ready` when it's next, ideally one or two at a time in build order so agents don't collide.

## One-time setup

- Secret `CLAUDE_CODE_OAUTH_TOKEN` (run `claude setup-token` with a Claude subscription) for the Claude workflows and the episode pipeline.
- Claude GitHub App installed on this repo.
- Branch protection on `main`: require a PR and the `CI / build` check.
- For releases: secrets `SIGNING_KEYSTORE_BASE64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.
