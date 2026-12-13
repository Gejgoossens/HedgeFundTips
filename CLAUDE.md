# HedgeFundTips

Personal Android app for one user on a Fairphone 6 (Android). When Tom Hayes publishes a new *Hedge Fund Tips* videocast episode, the phone gets a notification and the app shows a short Dutch summary, what he said about the owner's holdings, changes in his views, sector signals and new ideas, next to a portfolio view (stocks and ETFs with prices, charts, key stats and news).

Two halves:
- **Cloud (this repo):** a daily GitHub Actions job runs Claude on the owner's subscription (`CLAUDE_CODE_OAUTH_TOKEN`) to turn episode show notes into JSON files committed to this public repo.
- **Phone (the app):** fetches those JSON files, keeps the portfolio locally, gets prices from Yahoo Finance, filters everything against the holdings, notifies.

Source of truth for behaviour: `docs/spec.md`. Why things are the way they are: `docs/adr/`. Original plan and decisions: `docs/plan.md`. Visual direction: design v3 (see `docs/spec.md`, Design).

**This repo is public.** Never commit the owner's holdings, quantities, values, Saxo exports or any other personal data, not even in tests or fixtures: use made-up positions.

## How work happens here (the factory)

- Every change starts as a GitHub issue. No issue, no PR.
- Issues labelled `agent:ready` have clear acceptance criteria and may be picked up by an agent. Do not start on `needs:spec` or `needs:human` issues; ask a question in the issue instead.
- One issue → one branch → one PR. Branch name: `<type>/<issue-number>-<short-slug>`, e.g. `feat/4-episode-sync`.
- The PR body must contain `Closes #<n>` and fill in `.github/pull_request_template.md`.
- Keep PRs small (aim for under ~400 changed lines excluding generated files and data). If an issue is too big, split it: comment on the issue with a proposed split instead of building it all.
- Never push to `main`. Never merge your own PR; the human merges after testing the APK on the phone.

## Orchestration: one main agent, specialist subagents

The session the human talks to is the **orchestrator**. It owns the conversation, the decisions and the final PR, and delegates focused work to the subagents in `.claude/agents/` at its own judgment:

| Subagent | When the orchestrator uses it |
| --- | --- |
| `planner` | Before any non-trivial issue; when an issue may be too big |
| `android-implementer` | For each plan step that changes production code (app or pipeline) |
| `test-writer` | After new logic, or to reproduce a bug first |
| `reviewer` | After changes, and always before opening a PR |
| `ticket-writer` | When the human describes new work, or a plan proposes a split |

Rules for the orchestrator:
- Small, obvious changes (a typo, a one-file fix): do it yourself; delegating costs more than it saves.
- Default flow for an issue: `planner` → `android-implementer` (one step at a time) → `test-writer` → `reviewer` → fix findings → `/ship`.
- Give every subagent a self-contained brief: the issue number, the plan step, the files, and the acceptance criteria. Subagents start with a fresh context and can't see this conversation.
- Run subagents in parallel only when their files don't overlap; give parallel implementers `isolation: worktree`, then merge their branches yourself.
- Subagents never ask the human anything. They return questions; the orchestrator decides or asks the human.
- The orchestrator is accountable for the result: read every subagent's output critically and verify claims (run the build/tests yourself) before reporting done.

## Definition of done

1. All acceptance criteria in the issue are met, and each one is checked off in the PR body.
2. `./gradlew ktlintCheck detekt lint testDebugUnitTest assembleDebug` passes locally and in CI.
3. New logic has unit tests (domain and data layers at minimum; parsers get tests with fixture files). UI-only changes need at least a Compose preview.
4. `docs/spec.md` is updated if behaviour changed; a new ADR is added if an architectural decision was made.
5. No new Android permission, dependency, or network call without the issue explicitly asking for it.
6. No personal data in the diff (see above).

## Commands

```bash
./gradlew assembleDebug            # build debug APK -> app/build/outputs/apk/debug/
./gradlew testDebugUnitTest        # unit tests
./gradlew lint                     # Android lint
./gradlew ktlintCheck detekt       # style and static analysis
```

There is no emulator in CI. Network, notifications and file pickers sit behind interfaces so the logic around them is unit-testable with fakes (OkHttp's `MockWebServer` for HTTP clients).

## Architecture

- Kotlin, Jetpack Compose, Material 3. minSdk 34, targetSdk latest stable. Single `app` module.
- Layers: `ui` (Compose screens + ViewModels) → `domain` (pure Kotlin: portfolio maths, view-change detection, alert rules, import mapping) → `data` (Room, DataStore, network, system services).
- Dependency injection: Hilt. Background work: one WorkManager job (episode sync, price refresh, alerts). Persistence: Room for episodes, positions and price cache; DataStore for settings.
- HTTP: OkHttp + kotlinx.serialization. The domain layer never imports `android.*`, OkHttp or serialization types.
- Time comes from an injected `Clock`, never `System.currentTimeMillis()` directly, so rules are testable.
- Episode data pipeline: `.github/workflows/` + `pipeline/` (prompt, JSON schema, scripts). Output lives on the `data` branch (ADR 0003).

## Rules

- **Network only in two places:**
  - `data/episodes/`: the raw JSON files of this repo (`index.json`, `episodes/<n>.json`), fetched without a token.
  - `data/market/`: Yahoo Finance, only behind the `MarketDataSource` interface, so a second source is a small swap (ADR 0005).
  Anything else that seems to need the network: stop and flag it on the issue.
- **No Claude API and no API keys anywhere in the app.** "Ask in Claude" builds a prompt and hands it to the Claude Android app with a share intent (fallback: copy + open). Nothing is sent until the owner presses send in Claude (ADR 0006).
- **Holdings never leave the phone.** Only tickers go to Yahoo, never quantities, prices paid or values. Nothing about the portfolio is logged, uploaded or put in crash reports. The cloud pipeline knows nothing about the portfolio; the app filters (ADR 0004).
- **Not investment advice.** Summaries report what Tom said. The app never tells the owner to buy or sell, and no screen or notification phrases a summary as a recommendation. Keep the "not investment advice" line where summaries are shown.
- Money: `BigDecimal` (or minor units) for quantities, prices and values, never `Double`. Totals in EUR via FX rates from `MarketDataSource`.
- Write user-facing strings in `strings.xml` (English first; Dutch in `values-nl` when an issue asks). Episode content itself is already Dutch (`*_nl` fields).
- Prefer small, readable code over clever code. This app has one user; optimise for the next agent reading it.

## When unsure

Comment on the issue with the question, add the `needs:human` label, and stop. Do not guess on product behaviour.
