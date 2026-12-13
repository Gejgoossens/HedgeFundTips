# Plan

Status: agreed in the first planning session (2026-12-13). Design v3 confirmed by the owner (2026-12-13).

## Goal

When Tom Hayes publishes a new videocast episode on hedgefundtips.com, get a push notification on the phone and open a calm, minimal app that shows:

1. A short summary (3–5 points) of the episode, in Dutch.
2. Which of my holdings he mentioned, with sentiment (positive / neutral / negative) and a one-line note.
3. Changes in his view on a stock compared with earlier episodes, plus sector signals that touch a holding.
4. New ideas: tickers he mentions that I don't hold.
5. My portfolio: stocks and ETFs with quantity and average buy price, total value and return.
6. Per position: current price, day change, price chart (1D / 1W / 1M / 1Y / Max), key stats (market cap, P/E, dividend, 52-week range, next earnings) and recent news.
7. Add positions by hand (search by ticker or name) or import them from a Saxo Invest export file.

Only notify when there is a new episode. No weekly "nothing new" message (price and earnings alerts below are separate, opt-in notifications).

### Extra features (chosen 2026-12-13)

Around Tom:
- **Track record**: for every ticker he mentions, the price on the episode date versus now, and a hit rate over time.
- **Watchlist**: follow his new ideas with one tap, separate from the portfolio, showing performance since the mention.
- **Headwind alert**: a distinct notification when he is negative on something I hold (or on its sector).
- **Ask in Claude**: a button on an episode or stock that opens the Claude Android app with the context (episode summary, the stock, my question) ready to send. Runs on my own Claude account, so no API key anywhere in this app.

Around the portfolio and app:
- **ETF look-through**: what is inside each ETF, overlap with my single stocks, and breakdown by sector, country and currency.
- **Earnings and dividend calendar**: notification the day before a holding reports.
- **Price alert**: notification when a position moves more than a chosen % in a day.
- **Home screen widget** (Glance, as in PhoNoMo) with portfolio value and latest episode, plus a **hide amounts** toggle.

Out of scope: broker API connections, buy/sell signals, per-transaction history (quantity + average price is enough for now).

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
| History | One-time backfill of about two years of episodes (~100, from about #270 to now). The RSS feed only holds recent items, so the backfill fetches episode pages by number (`...-videocast-episode-<n>/`), skips missing numbers, and runs in batches of ~10 per workflow run until done. Can be extended further back later | Track record and "view changed" need a long history; batching keeps each run small and restartable |
| Market data | Yahoo Finance (unofficial endpoints) for quotes, charts, key stats and news, called from the app behind a `MarketDataSource` interface | Free, no account, covers Euronext stocks and European ETFs. Unofficial, so it may break: the interface keeps a second source (e.g. Finnhub) a small swap |
| Market data privacy | Only tickers are sent to Yahoo, never quantities or values. Prices cached in Room; refreshed on open and by the background job | Same privacy line as the holdings |
| Portfolio | Positions (ticker, exchange, type stock/ETF, quantity, average price, currency) stored in Room on the phone. Values shown in EUR, converted with Yahoo FX rates | One currency for totals |
| Import | Import of the Saxo Invest positions export (Excel/CSV), with a column-mapping step as fallback, plus manual entry. Exact columns to be confirmed from a sample export. No PDF/screenshot import | Works offline, no API key; Saxo is the only broker |
| Track record | Uses the episode date from the episode JSON and the price history from `MarketDataSource`; computed on the phone | No extra cloud work |
| ETF look-through | Start with Yahoo's top holdings and sector/country weights per ETF. Full holdings lists (issuer CSVs, e.g. iShares/Vanguard) only if top holdings turn out too thin | Yahoo gives top ~10 holdings only; full lists differ per issuer |
| Ask in Claude | No API key and no Claude API calls from the app. The app builds a prompt (episode summary, stock, my question; positions only if I tick that) and hands it to the Claude Android app via an Android share intent, falling back to copy + open | Uses my Claude subscription; nothing is sent until I press send in Claude |
| Alerts | Earnings, price and headwind alerts each have an on/off switch and run in the existing WorkManager job | One background job, no server |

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

**Phase 1: core (first version on the phone)**
1. Repo scaffold copied from PhoNoMo: Gradle setup, CLAUDE.md, `.claude/agents`, issue templates, CI, preview and release workflows.
2. Data pipeline: Actions workflow + prompt + JSON schema validation + two-year backfill in batches.
3. App data layer: fetch index, store episodes in Room, WorkManager job, notification.
4. Portfolio: positions in Room, manual add/edit, Saxo Invest import.
5. Market data: `MarketDataSource` + Yahoo implementation (quotes, chart, stats, news, FX), caching.
6. Screens from the mockups: Today, Stock detail, Portfolio, Add/Import, Episodes.
7. "View changed", sector signals and headwind alert (domain, unit tested).

**Phase 2: Tom insights**
8. Track record and watchlist.
9. Ask in Claude (share to the Claude app).

**Phase 3: portfolio depth and comfort**
10. ETF look-through.
11. Earnings/dividend calendar and price alerts.
12. Widget and hide amounts.

## Design

Mockups (private canvas): https://claude.ai/artifact/SvcwqQ1vHJb48wcYHxK6Uw
Version 3 (confirmed by the owner, 2026-12-13): playful but clean. Orange header block, white cards with a 2px black border and a hard offset shadow, coloured tiles (orange, purple, teal), soft blue-to-peach background, dark card with orange outline and a blue-to-orange gradient button for the new episode, chart line in a blue-to-orange gradient, Poppins. Floating pill navigation (Today, Portfolio, Episodes) plus an orange add button. Version 2 (calmer, Inter, navy and indigo) is kept on the canvas for comparison.

## How work happens (same factory as PhoNoMo)

- Every change starts as a GitHub issue with acceptance criteria. Labels as in PhoNoMo (`needs:spec`, `agent:ready`, `needs:human`, `type:*`, `area:*`, `priority:*`).
- Adding `agent:ready` starts the Claude GitHub workflow, which builds the issue on a branch and opens a PR. It runs on the Claude subscription via `CLAUDE_CODE_OAUTH_TOKEN`, so it uses account usage, not an API key.
- CI builds a debug APK on every PR; I test it on the phone and merge. Merges publish a preview build that Obtainium installs.
- Mark one or two issues `agent:ready` at a time, in build order, so agents don't collide.
- Product and design decisions are made in a separate chat and written into `docs/`, so build runs only need the issue and the repo.

## One-time setup

- Secret `CLAUDE_CODE_OAUTH_TOKEN` (same as PhoNoMo).
- Later, for releases: the signing secrets, as in PhoNoMo.
