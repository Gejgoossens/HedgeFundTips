"""Parse the FeedBurner RSS feed into episode items."""
import re
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from email.utils import parsedate_to_datetime

FEED_URL = "https://feeds.feedburner.com/HedgeFundTips"
_EPISODE = re.compile(r"episode\D{0,3}(\d+)", re.IGNORECASE)


@dataclass(frozen=True)
class FeedItem:
    episode: int
    date: str  # YYYY-MM-DD
    url: str
    title: str
    description: str


def episode_number(*texts):
    """First 'Episode <n>' found in the given texts (title, then link), or None."""
    for text in texts:
        match = _EPISODE.search(text or "")
        if match:
            return int(match.group(1))
    return None


def pub_date(text):
    """YYYY-MM-DD of an RSS pubDate, or None when missing or unreadable."""
    try:
        return parsedate_to_datetime(text.strip()).date().isoformat() if text else None
    except (TypeError, ValueError):
        return None


def parse_feed(xml_text):
    """Items with an episode number, newest first as in the feed. Items without a number are ignored."""
    root = ET.fromstring(xml_text)
    items = []
    seen = set()
    for item in root.iter("item"):
        title = (item.findtext("title") or "").strip()
        link = (item.findtext("link") or "").strip()
        number = episode_number(title, link)
        if number is None or number in seen:
            continue
        seen.add(number)
        date = pub_date(item.findtext("pubDate"))
        if date is None:
            # Without a date the episode can never pass the schema; skip it rather than fail it every day.
            print(f"feed: episode {number} has no usable pubDate, ignored")
            continue
        description = item.findtext("{http://purl.org/rss/1.0/modules/content/}encoded") or item.findtext(
            "description"
        ) or ""
        items.append(FeedItem(number, date, link, title, description))
    return items
