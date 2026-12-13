"""Backfill (#3): older episodes the feed no longer holds, fetched by number from the website.

Usage: python -m hft.backfill [--start N] [--limit N] <data-dir>   (summarise the next batch)
       python -m hft.backfill --pending [--start N] <data-dir>     (print how many numbers are left; no network)

Goes from just below the daily run's range (index["daily_from"]) down to --start, newest first, at most --limit per
run. Each run continues where the last one stopped, because done and skipped numbers are in index.json. Numbers
with no episode page are recorded in index["skipped"] and never tried again. To go further back later, lower --start.
"""
import html
import json
import re
import sys
import urllib.parse
from dataclasses import dataclass

from .feed import FeedItem
from .run import FETCH_ERRORS, http_get, process
from .store import DataDir

SITE = "https://www.hedgefundtips.com"
DEFAULT_START = 270
DEFAULT_LIMIT = 10
# A number that fails this many runs in a row (lookup or summary) is skipped, so it can't block the rest forever.
MAX_ATTEMPTS = 3
_DATE = re.compile(r"^\d{4}-\d{2}-\d{2}")


def next_numbers(index, start, limit):
    """The next numbers to do: below daily_from, from `start` up, not published or skipped yet; newest first.
    Empty when the daily run hasn't set daily_from yet (nothing to anchor on) or the range is done."""
    top = index.get("daily_from")
    if top is None:
        return []
    done = {e["episode"] for e in index["episodes"]} | set(index.get("skipped", []))
    return [n for n in range(top - 1, start - 1, -1) if n not in done][:limit]


@dataclass(frozen=True)
class Found:
    url: str
    date: str
    title: str


class NotFound(Exception):
    """The site answered and has no page for this episode number. Counted like a failure, so a search
    that missed the page once never skips it for good: only MAX_ATTEMPTS misses in a row do."""


def _is_episode_link(link, number):
    return re.search(rf"-episode-{number}/?$", urllib.parse.urlparse(link).path or "") is not None


def _from_rest(number, get):
    """WordPress REST search. None when it answered with posts, none of them this episode."""
    query = urllib.parse.urlencode({"search": f"episode {number}", "per_page": 50, "_fields": "link,date,title"})
    posts = json.loads(get(f"{SITE}/wp-json/wp/v2/posts?{query}"))
    if not isinstance(posts, list) or not posts:
        # An empty or odd answer proves nothing (a search for "episode N" always finds neighbouring episodes):
        # treat it like an unavailable endpoint, so it never leads to a permanent skip.
        raise ValueError(f"REST search gave {len(posts) if isinstance(posts, list) else 'no list'} results")
    print(f"  REST search for {number}: {len(posts)} results")
    for post in posts:
        link = post.get("link", "")
        date = post.get("date", "")
        if _is_episode_link(link, number) and _DATE.match(date):
            title = html.unescape(re.sub(r"<[^>]+>", "", (post.get("title") or {}).get("rendered", "")))
            return Found(link, date[:10], title.strip() or f"Episode {number}")
    return None


def _from_search_page(number, get):
    """The site's own search page, then the episode page for its date. None when no link matches."""
    page = get(f"{SITE}/?{urllib.parse.urlencode({'s': f'episode {number}'})}")
    links = [html.unescape(m) for m in re.findall(r'href="([^"]+)"', page)]
    link = next((u for u in links if u.startswith(SITE) and _is_episode_link(u, number)), None)
    if link is None:
        return None
    post = get(link)
    date = re.search(r'(?:article:published_time" content|datetime)="(\d{4}-\d{2}-\d{2})', post)
    title = re.search(r"<title>(.*?)</title>", post, re.S)
    if date is None:
        raise ValueError(f"no date on {link}")
    return Found(link, date.group(1), html.unescape(title.group(1)).strip() if title else f"Episode {number}")


def find_episode(number, get=http_get):
    """Finds the real page of an episode: the slug before -videocast-episode-<n> varies, so it is never guessed.
    Raises NotFound only when both lookups answered without a match; a fetch error propagates (retry next run)."""
    rest_answered = False
    try:
        found = _from_rest(number, get)
        rest_answered = True
    except (ValueError, *FETCH_ERRORS) as e:
        found = None
        print(f"  REST search for {number} failed ({e}); trying the search page")
    found = found or _from_search_page(number, get)
    if found is None and rest_answered:
        raise NotFound(number)
    if found is None:
        raise ValueError(f"search page has no episode {number}, REST search unavailable")
    return found


def backfill(data_dir, start=DEFAULT_START, limit=DEFAULT_LIMIT, get=http_get, process_items=process, log=print):
    """Resolves the next numbers and runs them through the daily pipeline. Returns (published, failed, skipped)."""
    store = DataDir(data_dir)
    index = store.load_index()
    items, failed = [], {}
    for number in next_numbers(index, start, limit):
        try:
            found = find_episode(number, get)
        except NotFound:
            failed[number] = "no episode page found"
            log(f"episode {number}: no page found; skipped after {MAX_ATTEMPTS} misses in a row")
            continue
        except (ValueError, *FETCH_ERRORS) as e:
            failed[number] = str(e)
            log(f"episode {number}: lookup failed ({e}); retried next run")
            continue
        items.append(FeedItem(number, found.date, found.url, found.title, ""))
    published, process_failed = process_items(items, data_dir, get=get, select=lambda new, _index, _limit: new)
    failed.update(process_failed)
    given_up = count_attempts(store, published, failed)
    for number in given_up:
        log(f"episode {number}: failed {MAX_ATTEMPTS} runs in a row, skipped for good")
    # A number that is now skipped (given up, or no show notes) is a final outcome, not a failure of this run.
    final = set(store.load_index().get("skipped", []))
    return published, {n: e for n, e in failed.items() if n not in final}, given_up


def count_attempts(store, published, failed):
    """Counts failed runs per number in index["backfill_attempts"]; returns the numbers now given up (skipped)."""
    index = store.load_index()  # process() saved its own changes
    attempts = {int(k): v for k, v in index.get("backfill_attempts", {}).items()}
    for number in published:
        attempts.pop(number, None)
    for number in index.get("skipped", []):  # process() may skip a number itself (no show notes)
        attempts.pop(number, None)
    failed = [n for n in failed if n not in index.get("skipped", [])]
    given_up = []
    for number in failed:
        attempts[number] = attempts.get(number, 0) + 1
        if attempts[number] >= MAX_ATTEMPTS:
            given_up.append(number)
            del attempts[number]
    if given_up:
        index["skipped"] = sorted(set(index.get("skipped", [])) | set(given_up))
    if attempts:
        index["backfill_attempts"] = {str(k): v for k, v in sorted(attempts.items())}
    else:
        index.pop("backfill_attempts", None)
    if published or failed:
        store.save_index(index)
    return given_up


def _options(argv):
    start, limit, rest, pending = DEFAULT_START, DEFAULT_LIMIT, [], False
    args = iter(argv)
    for arg in args:
        if arg == "--start":
            start = int(next(args))
        elif arg == "--limit":
            limit = int(next(args))
        elif arg == "--pending":
            pending = True
        else:
            rest.append(arg)
    return start, limit, rest, pending


def main(argv):
    try:
        start, limit, rest, pending = _options(argv)
    except (StopIteration, ValueError):
        print(__doc__)
        return 2
    if len(rest) != 1:
        print(__doc__)
        return 2
    if pending:
        print(len(next_numbers(DataDir(rest[0]).load_index(), start, sys.maxsize)))
        return 0
    published, failed, skipped = backfill(rest[0], start, limit)
    problems = DataDir(rest[0]).validate_all()
    for p in problems:
        print(f"validation: {p}")
    print(f"published: {published or 'none'}; skipped: {skipped or 'none'}; failed: {sorted(failed) or 'none'}")
    return 1 if failed or problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
