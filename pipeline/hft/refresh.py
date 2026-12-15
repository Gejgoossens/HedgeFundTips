"""Refresh (#38): add per-ticker detail to episodes published before the detail fields existed.

Usage: python -m hft.refresh [--limit N] <data-dir>   (redo the next batch, newest first)
       python -m hft.refresh --pending <data-dir>     (print how many are left; no network)

An episode needs a refresh when it has tickers and none of them has a detail field. Claude summarises it again, but
only the new fields are taken over (detail_nl, quote, timestamp per ticker, matched by symbol, and video_url): the
published summary, notes, sentiments and ticker list stay exactly as they were, so Tom's view history never changes.
index["detail_refreshed"] records an episode once a refresh added detail. A failure, or a summary that added no
detail (thin notes and a blocked transcript), is retried on later runs; after MAX_ATTEMPTS such runs (counted in
index["refresh_attempts"]) it is recorded as done anyway, so it can't cost a Claude call every run forever.
Exit code 1 only for real failures (and validation problems); "no detail" is expected and keeps the run green.
"""
import json
import subprocess
import sys

from .feed import FeedItem
from .run import FETCH_ERRORS, MIN_NOTES_CHARS, http_get, notes_for
from .store import DataDir, episode_errors
from .summarize import SummaryError, claude_cli, summarize
from .transcript import transcript_for, youtube_snippets

DEFAULT_LIMIT = 5
MAX_ATTEMPTS = 3
DETAIL_FIELDS = ("detail_nl", "quote", "timestamp")


class NoDetail(SummaryError):
    """The new summary added nothing. Retried like a failure, but expected (thin notes, blocked transcript), so it
    doesn't turn the workflow red."""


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


def merge_detail(published, fresh):
    """A copy of [published] with only the new fields from [fresh]: per ticker (same symbol) the detail fields, and
    the episode's video_url. Everything else stays as published."""
    merged = json.loads(json.dumps(published))
    by_symbol = {}
    for ticker in fresh.get("tickers") or []:
        if isinstance(ticker, dict) and isinstance(ticker.get("ticker"), str):
            by_symbol.setdefault(ticker["ticker"].upper(), ticker)
    for ticker in merged["tickers"]:
        source = by_symbol.get(ticker["ticker"].upper(), {})
        for field in DETAIL_FIELDS:
            if isinstance(source.get(field), str) and source[field].strip():
                ticker[field] = source[field]
    if isinstance(fresh.get("video_url"), str):
        merged["video_url"] = fresh["video_url"]
    return merged


def refresh_one(store, index, item, get, run, captions, log):
    """Adds detail to one published episode. Raises on any failure; the published file is then untouched."""
    published = json.loads(store.episode_path(item.episode).read_text(encoding="utf-8"))
    notes, _is_post, vid = notes_for(item, get)
    if len(notes) < MIN_NOTES_CHARS:
        raise SummaryError(f"no usable show notes ({len(notes)} characters)")
    transcript = transcript_for(vid, fetch=captions, log=log)
    merged = merge_detail(published, summarize(item, notes, run=run, transcript=transcript, vid=vid))
    errors = episode_errors(merged, item.episode)
    if errors:
        raise SummaryError("; ".join(errors))
    if needs_refresh(merged):
        # Counts as a failed try: a later run may get the transcript (often blocked, ADR 0009) and so more detail.
        raise NoDetail("the new summary added no detail")
    if merged != published:
        store.publish(index, merged, published["date"])
        store.save_index(index)  # right away, so a killed run never leaves a file that doesn't match its sha


def refresh(data_dir, limit=DEFAULT_LIMIT, get=http_get, run=claude_cli, captions=youtube_snippets, log=print):
    """Redoes the next `limit` episodes. Returns (refreshed, {number: reason} for every try that didn't add detail,
    the numbers among those that really failed rather than just got no detail)."""
    store = DataDir(data_dir)
    index = store.load_index()
    items = pending_items(store, index)[:limit]
    attempts = {int(k): v for k, v in index.get("refresh_attempts", {}).items()}
    done, failed, errors = [], {}, set()
    for item in items:
        log(f"episode {item.episode}: adding detail")
        # Count the try before Claude runs, so an episode that hangs until the step is killed still gives up.
        attempts[item.episode] = attempts.get(item.episode, 0) + 1
        _save_progress(store, index, done, attempts)
        try:
            refresh_one(store, index, item, get, run, captions, log)
        except (SummaryError, ValueError, subprocess.SubprocessError, *FETCH_ERRORS) as e:
            failed[item.episode] = str(e)
            if not isinstance(e, NoDetail):
                errors.add(item.episode)
            given_up = attempts[item.episode] >= MAX_ATTEMPTS
            log(f"  failed ({e}); {'giving up, kept as it was' if given_up else 'retried next run'}")
            if not given_up:
                _save_progress(store, index, done, attempts)
                continue
        else:
            log("  done")
        attempts.pop(item.episode, None)
        done.append(item.episode)
        # After every episode, so a step killed by its timeout keeps what this run learnt.
        _save_progress(store, index, done, attempts)
    return [n for n in done if n not in failed], failed, errors


def _save_progress(store, index, done, attempts):
    index["detail_refreshed"] = sorted(set(index.get("detail_refreshed", [])) | set(done))
    if attempts:
        index["refresh_attempts"] = {str(k): v for k, v in sorted(attempts.items())}
    else:
        index.pop("refresh_attempts", None)
    store.save_index(index)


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
    refreshed, failed, errors = refresh(rest[0], limit)
    problems = store.validate_all()
    for p in problems:
        print(f"validation: {p}")
    print(f"refreshed: {refreshed or 'none'}; failed (kept as they were): {sorted(failed) or 'none'}")
    return 1 if errors or problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
