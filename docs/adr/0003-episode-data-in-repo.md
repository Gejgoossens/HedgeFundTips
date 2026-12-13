# 0003: Episode JSON as raw files in this public repo, on a `data` branch

Date: 2026-12-13 · Status: accepted

## Context
The app needs the episode data without a server or token. `main` is protected (PRs only), so a bot committing to `main` every day would need a bypass or a PR per episode.

## Decision
The pipeline commits `index.json` and `episodes/<n>.json` to an orphan branch named `data`, using the workflow's `GITHUB_TOKEN`. The app reads them from `https://raw.githubusercontent.com/Gejgoossens/HedgeFundTips/data/…` without a token. `index.json` lists every episode number with its date and a content hash, so the app downloads only what changed. The JSON schema lives on `main` in `pipeline/`.

## Consequences
`main` stays clean and protected; data commits never trigger CI or preview builds. Everything in the data branch is public, which is fine: it only covers public show notes and every ticker mentioned, never the owner's holdings. Raw GitHub caches files for a few minutes; that is fine for a twice-daily poll.
