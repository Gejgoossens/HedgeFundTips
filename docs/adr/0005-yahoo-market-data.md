# 0005: Yahoo Finance behind `MarketDataSource`; network only in two places

Date: 2026-12-13 · Status: accepted

## Context
The portfolio view needs quotes, charts (1D/1W/1M/1Y/Max), key stats (market cap, P/E, dividend, 52-week range, next earnings), news, ETF top holdings and FX rates for Euronext stocks and European ETFs. The owner wants no accounts or API keys.

## Decision
Use Yahoo Finance's unofficial JSON endpoints, called from the app through a `MarketDataSource` interface in `data/market/`. Results are cached in Room and refreshed on app open and by the background job. Values are shown in EUR, converted with Yahoo FX rates. The app makes network calls only in `data/episodes/` (ADR 0003) and `data/market/`; the `INTERNET` permission is added for those two only.

## Consequences
Free and broad coverage, but unofficial: endpoints may change or rate-limit. The interface keeps a second source (e.g. Finnhub) a small swap, and the cache keeps the app usable offline.
