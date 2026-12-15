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
  - `backfill.py` does older episodes by number (#3): `python -m hft.backfill [--start N] [--limit N] <data-dir>`.
  - `transcript.py` takes the YouTube video embedded in the post (never a plain link) and fetches its English transcript (#40) with
    `youtube-transcript-api`. Best effort: YouTube often blocks cloud runners, and then only the notes are used
    (the log says "no transcript for video ..."). If that happens every time, the library supports a proxy.
  - `refresh.py` adds per-ticker detail to published episodes that have none (#38), taking over only the detail
    fields and `video_url` from a new summary (sentiments and notes stay as published); up to 3 tries each:
    `python -m hft.refresh [--limit N] <data-dir>`. The Backfill workflow runs it after the backfill, 5 per run.
- `.github/workflows/episodes.yml` runs it daily and on demand, then commits to `data` as `data: episode <n>`.
- `.github/workflows/backfill.yml` runs the backfill every 6 hours and on demand (inputs `start`, `limit`).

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

## Backfill (#3)

The feed only holds recent episodes, so older ones are found on the website by number. Each run takes the next
numbers below `daily_from`, newest first, down to the start number (default 270; the workflow input `start` or the
repository variable `BACKFILL_START`), at most 10 per run. Done and skipped numbers are in `index.json`, so every run
continues where the last one stopped; once the range is done a run only does a quick check and never starts Claude.
To go further back later, lower the start number. Nothing happens before the daily run has set `daily_from`.

Finding the page: the slug before `-videocast-episode-<n>` differs per episode, so it is never guessed.
`backfill.py` asks the site's WordPress REST search (`/wp-json/wp/v2/posts?search=episode <n>`) and takes the post
whose link ends in `-episode-<n>/`, with its date and title. If that endpoint fails or has no match, it reads the
site's search page (`/?s=episode <n>`) and then the episode page for its date (`article:published_time` or
`<time datetime>`). The episode then goes through the same steps as a daily one (notes, Claude, schema, `index.json`).

- No page: when the REST search answered with posts (neighbouring episodes) and neither lookup finds this one, that counts as a miss. Only after 3 misses in a row (counted in `backfill_attempts`, like failures) does the number go into `skipped`, so one search that ranked the page out of view never skips it. An empty or odd REST answer never counts as an answer. After the first live run, check the `skipped` list in `index.json` once.
- Anything else that fails (network, no date, an invalid summary) is retried on the next run. After 3 failed runs in
  a row (counted in `backfill_attempts`) the number is skipped too, so one bad episode never blocks the rest.

Both workflows share one concurrency group, so they never push to `data` at the same time.

Tests (run in CI): `cd pipeline && python -m unittest discover -s tests -t .`
