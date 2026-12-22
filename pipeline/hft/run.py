"""Daily run: new feed episodes -> summarise -> validate -> publish to the data directory.

Usage: python -m hft.run <data-dir>       (process new episodes from the feed)
       python -m hft.run --validate <dir>  (only validate what is there)
       python -m hft.run --tidy <dir>      (delete files a killed run left behind, then validate)
       python -m hft.run --redo N <dir>    (summarise published episode N again and replace it, #41)
Exit code 1 when any episode failed; valid episodes from the same run are still written.
"""
import http.client
import json
import subprocess
import sys
import urllib.parse
import urllib.request

from .feed import FEED_URL, FeedItem, parse_feed
from .notes import extract_text, post_embeds, post_links, post_notes
from .store import DataDir, episode_errors
from .summarize import SummaryError, claude_cli, summarize
from .transcript import transcript_for, video_id, youtube_snippets

MIN_NOTES_CHARS = 20
# Keeps one run well inside the job timeout.
MAX_PER_RUN = 10
# The very first run (empty index) only does the newest few; older episodes are the backfill's job (#3).
FIRST_RUN = 3
FETCH_ERRORS = (OSError, http.client.HTTPException)
# Tom's own written articles that an episode post links to (#41): often the post has only the video and such a link.
SITE_HOST = "www.hedgefundtips.com"
MAX_ARTICLES = 2
ARTICLE_CHARS = 60_000
_NOT_ARTICLES = ("/category/", "/tag/", "/author/", "/page/", "/feed", "/wp-", "videocast-episode", "podcast-episode")
# Site pages the post block can link to (a footer inside it) that are not Tom's market notes. Whole path segments only,
# so an article slug that merely starts with such a word ("about-face-in-rates") still counts.
_SITE_PAGES = {"terms", "terms-of-use", "terms-of-service", "terms-and-conditions", "privacy", "privacy-policy",
               "disclaimer", "disclosure", "disclosures", "contact", "contact-us", "about", "about-us", "subscribe",
               "login", "register", "cart", "checkout", "my-account", "account", "membership", "cookie-policy"}
USER_AGENT = "HedgeFundTips-pipeline (+https://github.com/Gejgoossens/HedgeFundTips)"


def http_get(url, timeout=60):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return response.read().decode("utf-8", errors="replace")


def article_urls(links, own_url=""):
    """The links of a post that point to an article on the site itself, at most MAX_ARTICLES, without duplicates:
    no category, tag or author pages and no (other) episode posts."""
    own = urllib.parse.urlsplit(own_url or "").path.rstrip("/")
    urls = []
    for link in links:
        parts = urllib.parse.urlsplit(urllib.parse.urljoin(f"https://{SITE_HOST}/", link))
        path = parts.path.rstrip("/")
        if parts.scheme not in ("http", "https") or parts.hostname not in (SITE_HOST, SITE_HOST[4:]):
            continue
        if not path or path == own or any(part in path.lower() for part in _NOT_ARTICLES):
            continue
        if _SITE_PAGES & set(path.lower().split("/")):
            continue
        url = f"https://{SITE_HOST}{path}/"
        if url not in urls:
            urls.append(url)
    return urls[:MAX_ARTICLES]


def linked_articles(page, get, own_url="", log=print):
    """Text of the articles the post links to, each headed by its URL, or "". Best effort: an unreadable article is
    left out."""
    texts = []
    for url in article_urls(post_links(page), own_url):
        try:
            text, _ = post_notes(get(url), limit=ARTICLE_CHARS)
        except FETCH_ERRORS as e:
            log(f"  linked article {url} not readable ({e})")
            continue
        if len(text) >= MIN_NOTES_CHARS:
            log(f"  linked article {url}: {len(text)} characters")
            texts.append(f"Article by Tom Hayes linked from the episode post ({url}):\n{text}")
    return "\n\n".join(texts)


def notes_for(item, get, log=print):
    """(show notes, is_post, video id): notes from the episode page, or the feed's own description if the page can't
    be read or has little text. is_post is True only when the page was read and has a post block: only then is
    "no notes" final. A failed fetch or a page without a post block (error or bot-check page) is retried.
    The video id is the YouTube video embedded in the post (#40), or None. Tom's articles that the post links to are
    added after the notes (#41)."""
    notes, is_post, page = "", False, ""
    try:
        if item.url:
            page = get(item.url)
            notes, is_post = post_notes(page)
    except FETCH_ERRORS as e:
        print(f"  page for episode {item.episode} not readable ({e}); using the feed text")
    vid = next(filter(None, map(video_id, post_embeds(page))), None)
    notes = notes if len(notes) > 200 else extract_text(item.description) or notes
    articles = linked_articles(page, get, item.url, log) if page else ""
    return (f"{notes}\n\n{articles}" if articles else notes), is_post, vid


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
            notes, is_post, vid = notes_for(item, get, log)
            if len(notes) < MIN_NOTES_CHARS:
                # Nothing to summarise: never let the model fill the gap under Tom's name.
                published_before = any(e["episode"] == item.episode for e in index["episodes"])
                if is_post and not published_before:  # a redo never marks a published episode as skipped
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


def redo(number, data_dir, **kwargs):
    """Summarises a published episode again and replaces it entirely (#41), for an episode published from sources
    that were too thin. Unlike hft.refresh this may change its sentiments and tickers. On failure the published file
    stays as it was. Returns process()'s result."""
    store = DataDir(data_dir)
    published = json.loads(store.episode_path(number).read_text(encoding="utf-8"))
    item = FeedItem(number, published["date"], published["url"], published["title_nl"], "")
    return process([item], data_dir, select=lambda items, _index, _limit: items, **kwargs)


def main(argv):
    if len(argv) == 3 and argv[0] == "--redo" and argv[1].isdigit():
        published, failed = redo(int(argv[1]), argv[2])
        problems = DataDir(argv[2]).validate_all()
        for p in problems:
            print(f"validation: {p}")
        print(f"redone: {published or 'none'}; failed (kept as it was): {sorted(failed) or 'none'}")
        return 1 if failed or problems else 0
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
