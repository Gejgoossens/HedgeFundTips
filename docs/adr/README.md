# Architecture decision records

One file per decision: `NNNN-short-title.md` with Context, Decision, Consequences. Add one whenever a PR makes a decision a future agent would otherwise have to guess.

| ADR | Decision |
| --- | --- |
| [0001](0001-native-kotlin-compose.md) | Native Kotlin + Compose, same stack as PhoNoMo |
| [0002](0002-summaries-in-github-actions.md) | Summaries made by Claude in a daily GitHub Actions job on the subscription |
| [0003](0003-episode-data-in-repo.md) | Episode JSON published as raw files in this repo, on a `data` branch |
| [0004](0004-holdings-only-on-phone.md) | Holdings live only on the phone; the app filters |
| [0005](0005-yahoo-market-data.md) | Yahoo Finance behind `MarketDataSource`; network only in two places |
| [0006](0006-no-api-keys-ask-in-claude.md) | No API keys in the app; "Ask in Claude" is a share intent |
| [0007](0007-local-notifications-workmanager.md) | Local notifications from one WorkManager job, no push server |
| [0008](0008-obtainium-distribution.md) | Distribution through GitHub releases and Obtainium |
| [0009](0009-youtube-transcript-source.md) | YouTube transcript as a best-effort second source for per-stock detail |
