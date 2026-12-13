"""Daily run: new feed episodes -> summarise -> validate -> publish to the data directory.

Usage: python -m hft.run <data-dir>       (process new episodes from the feed)
       python -m hft.run --validate <dir>  (only validate what is there)
Exit code 1 when any episode failed; valid episodes from the same run are still written.
"""
import subprocess
import sys
import urllib.request

from .feed import FEED_URL, parse_feed
from .notes import extract_notes, extract_text
from .store import DataDir, episode_errors
from .summarize import SummaryError, claude_cli, summarize

MIN_NOTES_CHARS = 20
# Keeps one run well inside the job timeout; older pending episodes follow on the next runs (or the backfill, #3).
MAX_PER_RUN = 10
USER_AGENT = "HedgeFundTips-pipeline (+https://github.com/Gejgoossens/HedgeFundTips)"


def http_get(url, timeout=60):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return response.read().decode("utf-8", errors="replace")


def notes_for(item, get):
    """Show notes from the episode page; the feed's own description if the page can't be read."""
    try:
        notes = extract_notes(get(item.url)) if item.url else ""
    except OSError as e:
        print(f"  page for episode {item.episode} not readable ({e}); using the feed text")
        notes = ""
    return notes if len(notes) > 200 else extract_text(item.description) or notes


def process(items, data_dir, get=http_get, run=claude_cli, log=print, limit=MAX_PER_RUN):
    """Publishes every item not yet in the index. Returns (published numbers, {number: reason})."""
    store = DataDir(data_dir)
    index = store.load_index()
    known = store.known_numbers(index)
    published, failed = [], {}
    pending = sorted((i for i in items if i.episode not in known), key=lambda i: i.episode)[-limit:]
    for item in pending:
        log(f"episode {item.episode}: {item.title}")
        try:
            notes = notes_for(item, get)
            if len(notes) < MIN_NOTES_CHARS:
                # Nothing to summarise: never let the model fill the gap under Tom's name.
                raise SummaryError(f"no usable show notes ({len(notes)} characters)")
            data = summarize(item, notes, run=run)
        except (SummaryError, OSError, ValueError, subprocess.SubprocessError) as e:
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
    if len(argv) == 2 and argv[0] == "--validate":
        problems = DataDir(argv[1]).validate_all()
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
