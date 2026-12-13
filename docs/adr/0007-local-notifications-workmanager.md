# 0007: Local notifications from one WorkManager job

Date: 2026-12-13 · Status: accepted

## Context
The owner wants a notification when a new episode is out, and later opt-in alerts (headwind, earnings, price). There is no server.

## Decision
One periodic WorkManager job (about twice a day) fetches `index.json`, stores new episodes, refreshes prices and evaluates alerts, then shows local notifications. Only a new episode notifies by default; there is no "nothing new" message. Each alert type has its own on/off switch and notification channel.

## Consequences
No Firebase or push server. A new episode can arrive up to about 12 hours after the pipeline publishes it, which is fine for a podcast.
