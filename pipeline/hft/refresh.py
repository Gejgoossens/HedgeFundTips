"""Refresh (#38): summarise published episodes again, so mentions made before the detail fields existed get them.

Usage: python -m hft.refresh [--limit N] <data-dir>   (redo the next batch, newest first)
       python -m hft.refresh --pending <data-dir>     (print how many are left; no network)

An episode needs a refresh when it has tickers and none of them has a detail field. Each episode is tried once:
index["detail_refreshed"] records it whatever the outcome, so an episode that keeps failing (or whose notes have no
more to say) never costs a Claude call every run. When a refresh fails, the published file stays as it was.
"""
import json
import sys

from .feed import FeedItem
from .run import http_get, process
from .store import DataDir

DEFAULT_LIMIT = 5
DETAIL_FIELDS = ("detail_nl", "quote", "timestamp")


def needs_refresh(data):
    tickers = [t for t in data.get("tickers", []) if isinstance(t, dict)]
    return bool(tickers) and not any(field in t for t in tickers for field in DETAIL_FIELDS)


def pending_items(store, index):
    """Episodes to redo, newest first, as feed items built from the published file."""
    done = set(index.get("detail_refreshed", []))
    items = []
    for number in sorted((e["episode"] for e in index["episodes"]), reverse=True):
        if number in done:
            continue
        data = json.loads(store.episode_path(number).read_text(encoding="utf-8"))
        if needs_refresh(data):
            items.append(FeedItem(number, data["date"], data["url"], data["title_nl"], ""))
    return items


def refresh(data_dir, limit=DEFAULT_LIMIT, get=http_get, process_items=process, log=print):
    """Redoes the next `limit` episodes through the daily pipeline. Returns (published, failed)."""
    store = DataDir(data_dir)
    items = pending_items(store, store.load_index())[:limit]
    if not items:
        return [], {}
    published, failed = process_items(items, data_dir, get=get, select=lambda new, _index, _limit: new, log=log)
    index = store.load_index()  # process() saved its own changes
    numbers = {i.episode for i in items}
    index["detail_refreshed"] = sorted(set(index.get("detail_refreshed", [])) | numbers)
    # These episodes are published: a page that now looks empty must not mark them as never-to-be-done.
    if index.get("skipped"):
        index["skipped"] = [n for n in index["skipped"] if n not in numbers]
        if not index["skipped"]:
            del index["skipped"]
    store.save_index(index)
    return published, failed


def _options(argv):
    limit, rest, pending = DEFAULT_LIMIT, [], False
    args = iter(argv)
    for arg in args:
        if arg == "--limit":
            limit = int(next(args))
        elif arg == "--pending":
            pending = True
        else:
            rest.append(arg)
    return limit, rest, pending


def main(argv):
    try:
        limit, rest, pending = _options(argv)
    except (StopIteration, ValueError):
        print(__doc__)
        return 2
    if len(rest) != 1:
        print(__doc__)
        return 2
    store = DataDir(rest[0])
    if pending:
        print(len(pending_items(store, store.load_index())))
        return 0
    published, failed = refresh(rest[0], limit)
    problems = store.validate_all()
    for p in problems:
        print(f"validation: {p}")
    print(f"refreshed: {published or 'none'}; failed (kept as they were): {sorted(failed) or 'none'}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
