# Plan

Status: agreed in the first planning session (2026-12-13). Design still being revised.

## Goal

When Tom Hayes publishes a new videocast episode on hedgefundtips.com, get a push notification on the phone and open a calm, minimal app that shows:

1. A short summary (3–5 points) of the episode, in Dutch.
2. Which of my holdings he mentioned, with sentiment (positive / neutral / negative) and a one-line note.
3. Changes in his view on a stock compared with earlier episodes, plus sector signals that touch a holding.
4. New ideas: tickers he mentions that I don't hold.

Only notify when there is a new episode. No weekly "nothing new" message.

## Decisions

| Topic | Decision | Why |
| --- | --- | --- |
| Platform | Native Android, same stack as PhoNoMo (Kotlin, Compose, Material 3, Hilt, Room, WorkManager, minSdk 34) | One phone (Android), proven setup, Obtainium updates |
| Distribution | Obtainium from GitHub pre-releases / releases, like PhoNoMo | No Play Store needed |
| Summarising | GitHub Actions cron (daily) runs Claude with `CLAUDE_CODE_OAUTH_TOKEN` | Runs in the cloud on the Claude subscription, no separate API key |
| Source | RSS: `http://feeds.feedburner.com/HedgeFundTips`; episode show notes | Episode pages have no per-episode YouTube link, so no video timestamps |
| Data | Workflow commits `data/episodes/<n>.json` and `data/index.json` to this public repo | App fetches raw files without a token |
| Privacy | Holdings live **only on the phone** (editable in the app). Cloud data covers every ticker mentioned; the app filters | Portfolio never leaves the device, repo can stay public |
| Notifications | WorkManager polls `index.json` (about twice a day) and shows a local notification | No push server or Firebase |
| History | First run backfills the last ~8 episodes | "View changed" works from day one |

## Episode JSON (draft)

```json
{
  "episode": 373,
  "date": "2026-12-11",
  "url": "https://www.hedgefundtips.com/...-episode-373/",
  "title_nl": "Chips veren op tot jaareinde, 2027 wordt lastiger",
  "summary_nl": ["...", "..."],
  "tickers": [
    { "ticker": "PYPL", "sentiment": "positive", "note_nl": "...", "theme": "value" }
  ],
  "sectors": [
    { "sector": "semiconductors", "sentiment": "negative", "horizon": "2027", "note_nl": "..." }
  ]
}
```

## Build order (each becomes one or more issues)

1. Repo scaffold copied from PhoNoMo: Gradle setup, CLAUDE.md, `.claude/agents`, issue templates, CI, preview and release workflows.
2. Data pipeline: Actions workflow + prompt + JSON schema validation + backfill.
3. App data layer: fetch index, store episodes in Room, WorkManager job, notification.
4. Screens from the mockups: Today, Holding detail, Archive.
5. Holdings editor and "view changed" logic (domain, unit tested).

## Design

Mockups (private canvas): https://claude.ai/artifact/SvcwqQ1vHJb48wcYHxK6Uw
Direction: minimal and clean, off-white ground, Inter, black type, colour only for meaning (green positive, orange warning). Not final yet.

## One-time setup

- Secret `CLAUDE_CODE_OAUTH_TOKEN` (same as PhoNoMo).
- Later, for releases: the signing secrets, as in PhoNoMo.
