# 0002: Summaries made by Claude in a daily GitHub Actions job

Date: 2026-12-13 · Status: accepted

## Context
Episodes need a Dutch summary, per-ticker sentiment and sector signals. The owner has a Claude subscription and wants no separate API key or server. The source is the FeedBurner RSS feed (`http://feeds.feedburner.com/HedgeFundTips`) and the episode show notes; episode pages have no per-episode YouTube link, so there are no transcripts or timestamps.

## Decision
A scheduled GitHub Actions workflow (daily) reads the feed, finds episodes not yet processed, and runs Claude Code (`anthropics/claude-code-action`) with `CLAUDE_CODE_OAUTH_TOKEN` and a fixed prompt to write one JSON file per episode. Output is validated against a JSON schema before it is committed. A one-time backfill of about two years (~#270 to now) fetches episode pages by number in batches of about 10 per run until done, skipping missing numbers.

## Consequences
Runs on the subscription, no API bill. Quality depends on the show notes, not the video. A schema check keeps a bad run from breaking the app. The pipeline knows nothing about the owner's portfolio (ADR 0004).
