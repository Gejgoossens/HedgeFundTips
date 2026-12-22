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
- Linked articles (#41): many videocast posts have only the video and a link to Tom's written article for that week. The pipeline also reads up to 2 articles on hedgefundtips.com that the post links to (not category, tag or author pages, site pages such as terms of use or privacy, and not other episode posts) and gives their text to Claude next to the show notes. An unreadable article is left out.
- A summary that talks about the sources ("the show notes contain no details") instead of what Tom said is not published: a title or summary point mentioning the show notes fails the episode, which is retried on the next run (#41).
- Redo (#41): the Episodes workflow has a `redo` input (an episode number). It summarises that published episode again and replaces it entirely, tickers and sentiments included; on failure the published file stays. The app picks up the new version through its changed sha.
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
  "video_url": "https://www.youtube.com/watch?v=...",
  "title_nl": "Chips veren op tot jaareinde, 2027 wordt lastiger",
  "summary_nl": ["...", "..."],
  "tickers": [
    { "ticker": "PYPL", "sentiment": "positive", "note_nl": "...", "theme": "value",
      "detail_nl": "...", "quote": "...", "timestamp": "12:34" }
  ],
  "sectors": [
    { "sector": "semiconductors", "sentiment": "negative", "horizon": "2027", "note_nl": "..." }
  ]
}
```

- `sentiment`: `positive` | `neutral` | `negative`. `summary_nl`: 3–5 strings. `theme`, `horizon` optional.
- Per ticker, optional detail for the mention screen (#38): `detail_nl` (2–4 Dutch sentences with his reasoning, numbers, price levels, timing), `quote` (one sentence copied word for word from the source) and `timestamp` (`m:ss` or `h:mm:ss` in the video). Sources are the show notes and, when YouTube gives it, the episode's automatic English transcript (#40, fetched by the cloud pipeline with `youtube-transcript-api`; best effort, because YouTube often blocks cloud runners, and then the notes alone are used). `video_url` (optional) is the YouTube video embedded in the episode's post (a plain link never counts: it may be another episode). The pipeline drops a `quote` that does not literally appear in the sources (or is shorter than 15 characters) and a `timestamp` that does not; a quote found in the transcript gets the time of its paragraph, and with a transcript that is the only way to get a timestamp (without one, the time must be in the show notes). So the app never shows made-up words or times as Tom's (ADR 0009). Episodes published before these fields existed get detail from the Backfill workflow (`hft.refresh`, 5 per run): Claude summarises them again, but only the detail fields and `video_url` are taken over, so published sentiments, notes and tickers never change. Done numbers are in `index.json` `detail_refreshed`; a failure or a summary that added no detail is retried up to 3 runs (`refresh_attempts`), then counts as done.
- Tickers are Yahoo-style symbols where possible (US tickers plain, others with exchange suffix, e.g. `ASML.AS`).
- `index.json`: `{ "updated": "<ISO time>", "episodes": [ { "episode": 373, "date": "2026-12-11", "sha": "<SHA-256 of the file bytes>" } ], "skipped": [ ... ] }`. `skipped` (optional) lists numbers that will never get a summary: no episode page (backfill) or a page without show notes. They are not retried. `daily_from` (optional) is the lowest number the daily run handles, set by its first run; older ones are for the backfill. The app ignores both. Schemas: `pipeline/episode.schema.json`, `pipeline/index.schema.json`.
- Episode number, date and URL in a published file always come from the feed, never from the model.

## Episodes in the app

- One WorkManager job runs about every 12 hours (network required). It fetches `index.json`, downloads new or changed episode files and stores them in Room, then decides what to notify.
- A new episode shows one local notification: the episode title plus "Tom mentioned ..." for holdings he named, if any. Tapping it opens the episode. The lock screen shows only the title. No notification when nothing is new.
- The job remembers the highest episode number it has handled. The first sync after install (backfill) only sets that mark and notifies nothing; each later episode notifies at most once, and older episodes that arrive later (pipeline backfill) never notify. At most 3 notifications per run (the newest).
- The notification permission is asked on launch; without it the app works and shows no notifications. Episodes that arrive while the permission is off are not notified later when it is turned on (the mark still moves), so turning it on never brings a burst of old notifications.
- Episodes are kept offline; the app works without network on what it has.
- Opening Today also runs an episode sync (no notification), so new episodes show up even before the background job exists.
- The episode screen opens from an explicit intent to `MainActivity` with data `hedgefundtips://episode/<number>`; the new-episode notification (#5) builds that intent. There is deliberately no manifest intent filter, so other apps and web pages can't open it.
- Sync is tolerant: unknown JSON fields are ignored, an unknown sentiment is stored as "unknown", and an episode file that can't be fetched or read is skipped and retried on the next sync. If `index.json` can't be fetched, nothing stored changes.

## Portfolio

- A position: ticker (Yahoo symbol), exchange, name, type (stock / ETF), quantity, average buy price, currency. Stored in Room on the phone only (ADR 0004).
- Add by hand: search by ticker or name (Yahoo search), then enter quantity and average price. Edit and delete. Only stocks and ETFs are offered. Amounts accept a Dutch decimal comma (`12,5`, `1.234,56`) or a decimal dot (`12.5`); ambiguous input such as `1.000` or `1,234.56` is refused; quantity must be above 0 and the price 0 or more. The currency comes from the instrument's quote and can be changed (pence codes such as `GBp` keep their case). A holding is identified by its ticker (the Yahoo symbol, which already names the listing, e.g. `ASML.AS`), so there is one position per ticker; adding one that is already held shows an error. Until the stock screen (#12) exists, its placeholder has an "Edit position" button.
- File import (now): Portfolio → "Import file" opens the system file picker (no permission). The app reads its own CSV format: header `ticker;name;exchange;type;quantity;average_price;currency` (`;` or `,`; only ticker, quantity, average_price and currency are required; type is STOCK or ETF, default STOCK). Amounts take a decimal point, or a Dutch comma in a `;` file; there is no quoting, and a row with more cells than the header is skipped. A held ticker keeps its name and type when the file leaves them out. Positions are merged, one per ticker: a ticker already held is overwritten (it keeps its exchange), others are added, and a ticker repeated in the file counts once (last row wins); bad lines are skipped and their line numbers shown. The file never leaves the phone.
- Import: a Saxo Invest positions export (Excel or CSV). The importer maps known Saxo columns; when columns are not recognised it shows a column-mapping step. Shows a preview before saving; import replaces or merges (owner chooses). **Exact columns to be confirmed from a sample export** (`needs:human`).
- Totals in EUR: value = quantity × last price, converted with the latest FX rate. Return = value − cost (quantity × average price, converted at today's rate), absolute and %. Day change from the previous close.
- Pence quotes (`GBp`, `GBX`) are divided by 100 and treated as GBP. A position without a quote (or without an FX rate) shows "no price" and is left out of the totals, which report how many were left out. Return % is empty when cost is zero.
- Money is exact (`BigDecimal`); amounts are shown with the currency symbol and Dutch formatting (`€ 48.210,40`).

## Market data

- `MarketDataSource` interface; first implementation: Yahoo Finance unofficial endpoints (ADR 0005). Provides: search, quotes (price, previous close, currency), chart series per range, key stats, news, FX rates, and later ETF top holdings and earnings dates.
- Only tickers are sent, never quantities or values.
- Cached in Room. Refreshed when the app opens (if older than a few minutes) and by the background job. Shows the cached value with its time when offline.
- Default cache ages: quotes and the 1D chart 5 minutes, other chart ranges 6 hours, FX rates 1 hour. Quotes come from Yahoo's v8 chart endpoint (no cookie or crumb needed); FX from pairs such as `USDEUR=X`. A failed refresh never crashes: the screen gets the cached value, its time and the error.
- Key stats (market cap, P/E, dividend yield, 52-week range, next earnings, sector, industry) come from Yahoo's v10 `quoteSummary`, which needs a cookie (from `fc.yahoo.com`) and a crumb (`v1/test/getcrumb`); both are kept in memory only and renewed once when Yahoo refuses them. Cached for 24 hours. Fields Yahoo doesn't have (an ETF has no P/E or sector) stay empty.
- News comes from the v1 search endpoint (up to 10 stories, newest first, https links only), cached for 1 hour. Links open in the browser; the app never fetches articles.
- Sector names: `domain/market/Sectors` is the one table from Yahoo's sector and industry to the pipeline's lower-case sector names. A holding belongs to its broad sector (`Technology` -> `technology`) and, where the industry is more specific, that name too (`Semiconductors` -> `semiconductors`). Signal names are normalised the same way (`semis`, `chips` -> `semiconductors`).

## Insights (phase 1)

- **View changed**: for each ticker in a new episode, compare its sentiment with the most recent earlier episode that mentioned it. A different sentiment is a view change ("was positive, now negative"). A first-ever mention is "new", not a change; an unknown sentiment is never a change. When an episode names a ticker twice, its first mention counts. Shown on the episode and the stock.
- **Sector signals**: a sector entry touches a holding when the holding's sector or industry (from key stats, mapped by `Sectors`) matches; shown on the episode and the stock (the stock looks at the last 10 episodes). ETFs have no sector and are never touched.
- **Ticker matching** (`SymbolMatcher`, used everywhere episodes meet positions): case, share-class spelling (`BRK.B` = `BRK-B`) and Yahoo exchange suffixes don't matter, so Tom's `ASML` matches a holding `ASML.AS`. The rare cost: two different companies with the same root on different exchanges (`AI` and `AI.PA`) also match. Two positions with the same root count as one holding when matching episodes. `L`, `F`, `T` and `V` are treated as exchanges, while `.PR` stays a preferred share.
- **Headwind alert**: when a new episode is negative on a holding, or on a holding's sector, show a separate notification (own channel "Headwind alerts", on by default, switch in Settings, reachable from Today). It comes in addition to the new-episode notification, for the same episodes only: never for backfilled episodes, and at most once per episode. The title lists the affected holdings; the text says what Tom said ("Tom was negative on AAA", "Tom was negative on semiconductors (BBB)"), never advice. The lock screen shows only "Headwind alerts". Sectors are only looked up (cached key stats) when the episode is negative on a sector. If key stats can't be fetched at that moment and aren't cached (offline), a sector-only headwind for that episode is lost, because each episode is handled only once. A headwind on the ticker itself needs no lookup.
- All three are pure domain logic in `domain/`, unit tested.

## Screens (design v3)

Floating pill navigation with three tabs (Today, Portfolio, Episodes) plus an orange add button.

- **Today**: orange header block with greeting, total value, today's change and total return; three coloured tiles (mentioned by Tom, stocks, ETFs); portfolio value chart with range chips; the dark "new episode" card with title, short line and a gradient "Read summary" button; list of holdings (badge when Tom mentioned it).
- **Episode**: title, date, link to the show notes, summary points, holdings mentioned (sentiment + note), view changes, sector signals, new ideas, and the "not investment advice" line.
- **Episodes**: list of episodes, newest first. Pull down to sync episodes now (new ones, and ones the pipeline summarised again); holding matches update with them. No notification, as when Today syncs.
- **Mention** (#38): what Tom said about one ticker in one episode: ticker (and the holding's name), episode number, date and title, sentiment with "was …" when his view changed since the mention before, the short note, the fuller detail, his quote and where in the video it is, when the episode has them; buttons to the whole episode, the video on YouTube (at that time, when known; opens outside the app) and the show notes; the "not investment advice" line. Without detail it shows the note and says no more detail is available for this episode. Opened from "What Tom said" on the stock screen and from the mention cards on the episode screen.
- **Portfolio**: totals in EUR (value, day change, return) with the prices' "as of" time, then holdings split into Stocks and ETFs (filter chips All / Stocks / ETFs), largest value first, each with ticker, name, value, day change and return. Pull down to refresh prices now, whatever the cache age; offline it keeps the cached prices and says some could not be refreshed. Nothing is hidden yet (hide-amounts is phase 3). Two view chips at the top: **Positions** (the list above) and **Tom's view**, a management overview of the episodes on the phone: a summary line (how many holdings Tom is negative, positive or neutral on, and how many he didn't name), then the holdings grouped by Tom's latest view, negative first, then positive, neutral and not mentioned. Each row shows ticker, name, own return, Tom's latest sentiment, his note, the episode number and date, and "Was …" when his view changed since the mention before; tapping opens the stock. Below that, **New ideas from Tom**: tickers from the 10 newest episodes that no position matches and whose latest mention there is positive, newest first, with how often they were named; tapping opens the episode. The overview only reports what Tom said; it never tells the owner to buy or sell, and keeps the not-investment-advice line.
- **Stock detail**: price and day change in the instrument's currency with the prices' "as of" time (and a stale note offline), chart with 1D/1W/1M/1Y/Max, the position (quantity, average price, value and return in EUR), key stats (fields the source lacks are left out; a next-earnings date in the past is hidden), "What Tom said" (every episode mentioning the ticker, newest first, with sentiment, note and "was …" when his view changed, each opening the mention screen; plus recent sector signals touching it, each opening the episode), and recent news (opens the browser). Edit opens the position form; Delete asks for confirmation, then goes back.
- **Add / Import**: search and manual entry; Saxo import with mapping and preview.

Design v3 (confirmed by the owner, 2026-12-13): playful but clean. Orange header block (#F07A1A), white cards with a 2px black border and a hard offset shadow (3×4), coloured tiles (orange, purple, teal gradients), soft blue-to-peach background, a dark card with an orange outline and a blue-to-orange gradient button for the new episode, chart line in a blue-to-orange gradient, Poppins. Gains green, losses red, always with a sign. Mockups: https://claude.ai/artifact/SvcwqQ1vHJb48wcYHxK6Uw (private canvas). Tokens: `app/src/main/java/app/hedgefundtips/ui/theme/`.

## Later phases

- **Phase 2**: track record (price on the episode date vs now, hit rate) and watchlist; "Ask in Claude" as a share intent to the Claude app (ADR 0006).
- **Phase 3**: ETF look-through (Yahoo top holdings, sector/country/currency weights, overlap); earnings and dividend calendar and price alerts (opt-in, same background job); Glance home screen widget with a hide-amounts toggle.
