"""Daily run: new feed episodes -> summarise -> validate -> publish to the data directory.

Usage: python -m hft.run <data-dir>       (process new episodes from the feed)
       python -m hft.run --validate <dir>  (only validate what is there)
       python -m hft.run --tidy <dir>      (delete files a killed run left behind, then validate)
Exit code 1 when any episode failed; valid episodes from the same run are still written.
"""
import http.client
import subprocess
import sys
import urllib.request

from .feed import FEED_URL, parse_feed
from .notes import extract_text, post_links, post_notes
from .store import DataDir, episode_errors
from .summarize import SummaryError, claude_cli, summarize
from .transcript import transcript_for, video_id, youtube_snippets

MIN_NOTES_CHARS = 20
# Keeps one run well inside the job timeout.
MAX_PER_RUN = 10
# The very first run (empty index) only does the newest few; older episodes are the backfill's job (#3).
FIRST_RUN = 3
FETCH_ERRORS = (OSError, http.client.HTTPException)
USER_AGENT = "HedgeFundTips-pipeline (+https://github.com/Gejgoossens/HedgeFundTips)"


def http_get(url, timeout=60):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return response.read().decode("utf-8", errors="replace")


def notes_for(item, get):
    """(show notes, is_post, video id): notes from the episode page, or the feed's own description if the page can't
    be read or has little text. is_post is True only when the page was read and has a post block: only then is
    "no notes" final. A failed fetch or a page without a post block (error or bot-check page) is retried.
    The video id is the YouTube video in the post (or else the feed text) (#40), or None."""
    notes, is_post, page = "", False, ""
    try:
        if item.url:
            page = get(item.url)
            notes, is_post = post_notes(page)
    except FETCH_ERRORS as e:
        print(f"  page for episode {item.episode} not readable ({e}); using the feed text")
    vid = next(filter(None, map(video_id, post_links(page))), None) or video_id(item.description)
    return (notes if len(notes) > 200 else extract_text(item.description) or notes), is_post, vid


def pending_items(items, index, limit):
    """New episodes to do this run, newest `limit` of them, never below index["daily_from"]: older ones belong
    to the backfill (#3). The first run (no daily_from yet) takes only the newest FIRST_RUN and sets daily_from
    to the oldest of those, so any of them that fail are retried on later runs."""
    known = {e["episode"] for e in index["episodes"]} | set(index.get("skipped", []))
    new = sorted((i for i in items if i.episode not in known), key=lambda i: i.episode)
    if "daily_from" not in index:
        new = new[-min(limit, FIRST_RUN):]
        if new:
            index["daily_from"] = new[0].episode
        return new
    return [i for i in new if i.episode >= index["daily_from"]][-limit:]


def process(
    items,
    data_dir,
    get=http_get,
    run=claude_cli,
    log=print,
    limit=MAX_PER_RUN,
    select=pending_items,
    captions=youtube_snippets,
):
    """Publishes the items `select` picks (default: new feed episodes, see pending_items).
    Returns (published numbers, {number: reason}). The backfill passes its own, already chosen items."""
    store = DataDir(data_dir)
    index = store.load_index()
    published, failed = [], {}
    had_floor = "daily_from" in index
    pending = select(items, index, limit)
    if "daily_from" in index and not had_floor:
        store.save_index(index)  # keeps daily_from even if every episode of the first run fails
    for item in pending:
        log(f"episode {item.episode}: {item.title}")
        try:
            notes, is_post, vid = notes_for(item, get)
            if len(notes) < MIN_NOTES_CHARS:
                # Nothing to summarise: never let the model fill the gap under Tom's name.
                if is_post:
                    # The post is there and has no notes: that won't change, so stop retrying it every day.
                    index["skipped"] = sorted(set(index.get("skipped", [])) | {item.episode})
                    store.save_index(index)
                raise SummaryError(f"no usable show notes ({len(notes)} characters)")
            transcript = transcript_for(vid, fetch=captions, log=log)
            data = summarize(item, notes, run=run, transcript=transcript, vid=vid)
        except (SummaryError, ValueError, subprocess.SubprocessError, *FETCH_ERRORS) as e:
            failed[item.episode] = str(e)
            log(f"  failed: {e}")
            continue
        errors = episode_errors(data, item.episode)
        if errors:
            failed[item.episode] = "; ".join(errors)
            log(f"  invalid, not published: {failed[item.episode]}")
            continue
        store.publish(index, data, item.date)
        # Save after every episode, so a crash later in the run never leaves a file without its index entry.
        store.save_index(index)
        published.append(item.episode)
        log("  published")
    return published, failed


def main(argv):
    if len(argv) == 2 and argv[0] in ("--validate", "--tidy"):
        store = DataDir(argv[1])
        if argv[0] == "--tidy":
            for name in store.tidy():
                print(f"removed stray {name}")
        problems = store.validate_all()
        for p in problems:
            print(p)
        return 1 if problems else 0
    if len(argv) != 1:
        print(__doc__)
        return 2
    published, failed = process(parse_feed(http_get(FEED_URL)), argv[0])
    problems = DataDir(argv[0]).validate_all()
    for p in problems:
        print(f"validation: {p}")
    print(f"published: {published or 'none'}; failed: {sorted(failed) or 'none'}")
    return 1 if failed or problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
