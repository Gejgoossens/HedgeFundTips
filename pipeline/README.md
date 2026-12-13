# Episode pipeline

Turns new *Hedge Fund Tips* episodes into Dutch episode JSON on the `data` branch (ADR 0002, ADR 0003).
It knows nothing about the owner's portfolio (ADR 0004).

- `episode.schema.json`, `index.schema.json`: the published format (`docs/spec.md`, Episode JSON).
- `prompt.md`: the fixed instructions Claude gets for every episode.
- `hft/`: Python (stdlib + `jsonschema`).
  - `feed.py` reads the FeedBurner RSS; the episode number comes from the title or the link (`…-episode-<n>/`).
  - `notes.py` pulls the show notes text out of the episode page (falls back to the feed text).
  - `summarize.py` runs `claude -p` with the prompt; episode number, date and URL always come from the feed.
  - `store.py` writes `episodes/<n>.json` and `index.json` (`sha` = SHA-256 of the file bytes) and validates.
  - `run.py` ties it together: `python -m hft.run <data-dir>`, or `--validate <data-dir>`.
- `.github/workflows/episodes.yml` runs it daily and on demand, then commits to `data` as `data: episode <n>`.

Behaviour: at most 10 new episodes per run (newest first), and never one below `daily_from` in `index.json` (older ones are
for the backfill, #3). The very first run does only the newest 3 and sets `daily_from` to the oldest of those. Show
notes come only from the post content on the page (the `entry-content` block, else the first `<article>`), or the
feed text; an episode with no usable notes is not sent to Claude. If its page is a real post that simply has no notes, the
number goes into `skipped` so it isn't retried every day; if the page could not be fetched or is not a post (an error or bot-check page), it is retried on the next
run. Either way it fails that run so it is noticed. Episodes already in `index.json` are never redone, so re-runs
change nothing. An episode whose reply is not valid JSON or fails the schema is not published and makes the run fail;
valid episodes from the same run are still committed. `index.json` is written atomically, and before committing the
workflow runs `--tidy`, which removes files a killed run left behind and validates; nothing is committed if that
fails. Without the `CLAUDE_CODE_OAUTH_TOKEN` secret the workflow logs that and succeeds.

Tests (run in CI): `cd pipeline && python -m unittest discover -s tests -t .`
