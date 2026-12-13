# HedgeFundTips spec

Status: derived from `docs/plan.md` (planning session 2026-12-13). When this file and the plan disagree, ask on the issue; once agreed, this file wins. Decisions and their reasons: `docs/adr/`.

Summaries of public show notes, for personal use. **Not investment advice.** The app reports what Tom Hayes said; it never tells the owner to buy or sell.

## Product

When Tom Hayes publishes a new *Hedge Fund Tips* videocast episode, the phone gets a notification. The app is calm and minimal and shows:

1. A short Dutch summary (3–5 points) of the episode.
2. Which of the owner's holdings he mentioned, with sentiment (positive / neutral / negative) and a one-line note.
3. Changes in his view on a stock compared with earlier episodes, and sector signals that touch a holding.
4. New ideas: tickers he mentions that the owner doesn't hold.
5. The portfolio: stocks and ETFs with quantity and average buy price, total value and return, in EUR.
6. Per position: current price, day change, price chart (1D / 1W / 1M / 1Y / Max), key stats (market cap, P/E, dividend, 52-week range, next earnings) and recent news.
7. Adding positions by hand (search by ticker or name) or importing them from a Saxo Invest export.

Out of scope: broker API connections, buy/sell signals, per-transaction history (quantity + average price is enough), PDF or screenshot import.

## Episode data (cloud)

- Source: the FeedBurner RSS feed `https://feeds.feedburner.com/HedgeFundTips` and each episode's show notes on hedgefundtips.com. No video, no transcripts.
- A GitHub Actions workflow runs daily. For each episode not yet in `index.json` it runs Claude (subscription, `CLAUDE_CODE_OAUTH_TOKEN`) with the prompt in `pipeline/` and writes `episodes/<n>.json`.
- Every file is validated against `pipeline/episode.schema.json` before commit; an invalid file fails the run and is not published.
- Output goes to the `data` branch (ADR 0003): `index.json` and `episodes/<n>.json`. The app reads them from raw.githubusercontent.com without a token.
- Backfill: about two years back (from about #270 to now). The feed only holds recent items, so the backfill (`backfill.yml`, every 6 hours) finds episode pages by number (`…-videocast-episode-<n>/`, the real URL looked up through the site's search, never guessed), newest first below `daily_from`, about 10 per run until done. Numbers whose page was not found, or that failed, 3 runs in a row go into `skipped`. It can be extended further back later by lowering the start number (`BACKFILL_START`). Details: `pipeline/README.md`.
- The pipeline covers every ticker mentioned. It knows nothing about the owner's portfolio.

### Episode JSON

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

- `sentiment`: `positive` | `neutral` | `negative`. `summary_nl`: 3–5 strings. `theme`, `horizon` optional.
- Tickers are Yahoo-style symbols where possible (US tickers plain, others with exchange suffix, e.g. `ASML.AS`).
- `index.json`: `{ "updated": "<ISO time>", "episodes": [ { "episode": 373, "date": "2026-12-11", "sha": "<SHA-256 of the file bytes>" } ], "skipped": [ ... ] }`. `skipped` (optional) lists numbers that will never get a summary: no episode page (backfill) or a page without show notes. They are not retried. `daily_from` (optional) is the lowest number the daily run handles, set by its first run; older ones are for the backfill. The app ignores both. Schemas: `pipeline/episode.schema.json`, `pipeline/index.schema.json`.
- Episode number, date and URL in a published file always come from the feed, never from the model.

## Episodes in the app

- One WorkManager job runs about twice a day (network required). It fetches `index.json`, downloads new or changed episode files and stores them in Room.
- A new episode (one not seen before) shows one local notification: the episode title plus a line about holdings he mentioned, if any. Tapping it opens the episode. No notification when nothing is new. The first sync after install (backfill) does not notify.
- Episodes are kept offline; the app works without network on what it has.

## Portfolio

- A position: ticker (Yahoo symbol), exchange, name, type (stock / ETF), quantity, average buy price, currency. Stored in Room on the phone only (ADR 0004).
- Add by hand: search by ticker or name (Yahoo search), then enter quantity and average price. Edit and delete.
- Import: a Saxo Invest positions export (Excel or CSV). The importer maps known Saxo columns; when columns are not recognised it shows a column-mapping step. Shows a preview before saving; import replaces or merges (owner chooses). **Exact columns to be confirmed from a sample export** (`needs:human`).
- Totals in EUR: value = quantity × last price, converted with the latest FX rate. Return = value − cost (quantity × average price, converted at today's rate), absolute and %. Day change from the previous close.
- Money is exact (`BigDecimal`); amounts are shown with the currency symbol and Dutch formatting (`€ 48.210,40`).

## Market data

- `MarketDataSource` interface; first implementation: Yahoo Finance unofficial endpoints (ADR 0005). Provides: search, quotes (price, previous close, currency), chart series per range, key stats, news, FX rates, and later ETF top holdings and earnings dates.
- Only tickers are sent, never quantities or values.
- Cached in Room. Refreshed when the app opens (if older than a few minutes) and by the background job. Shows the cached value with its time when offline.

## Insights (phase 1)

- **View changed**: for each ticker in a new episode, compare its sentiment with the most recent earlier episode that mentioned it. A different sentiment is a view change ("was positive, now negative"). Shown on the episode and the stock.
- **Sector signals**: a sector entry touches a holding when the holding's sector (from market data) matches; shown on the episode and the stock.
- **Headwind alert**: when a new episode is negative on a holding, or on a holding's sector, show a separate notification (own channel, on by default, switch in settings).
- All three are pure domain logic in `domain/`, unit tested.

## Screens (design v3)

Floating pill navigation with three tabs (Today, Portfolio, Episodes) plus an orange add button.

- **Today**: orange header block with greeting, total value, today's change and total return; three coloured tiles (mentioned by Tom, stocks, ETFs); portfolio value chart with range chips; the dark "new episode" card with title, short line and a gradient "Read summary" button; list of holdings (badge when Tom mentioned it).
- **Episode**: title, date, link to the show notes, summary points, holdings mentioned (sentiment + note), view changes, sector signals, new ideas, and the "not investment advice" line.
- **Episodes**: list of episodes, newest first.
- **Portfolio**: holdings with value, day change and return; totals.
- **Stock detail**: price, day change, chart with ranges, key stats, what Tom said over time, news.
- **Add / Import**: search and manual entry; Saxo import with mapping and preview.

Design v3 (confirmed by the owner, 2026-12-13): playful but clean. Orange header block (#F07A1A), white cards with a 2px black border and a hard offset shadow (3×4), coloured tiles (orange, purple, teal gradients), soft blue-to-peach background, a dark card with an orange outline and a blue-to-orange gradient button for the new episode, chart line in a blue-to-orange gradient, Poppins. Gains green, losses red, always with a sign. Mockups: https://claude.ai/artifact/SvcwqQ1vHJb48wcYHxK6Uw (private canvas). Tokens: `app/src/main/java/app/hedgefundtips/ui/theme/`.

## Later phases

- **Phase 2**: track record (price on the episode date vs now, hit rate) and watchlist; "Ask in Claude" as a share intent to the Claude app (ADR 0006).
- **Phase 3**: ETF look-through (Yahoo top holdings, sector/country/currency weights, overlap); earnings and dividend calendar and price alerts (opt-in, same background job); Glance home screen widget with a hide-amounts toggle.
