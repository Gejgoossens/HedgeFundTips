"""Extract the show notes text from an episode page."""
import re
from html.parser import HTMLParser

_CONTENT_CLASSES = ("entry-content", "post-content", "elementor-widget-theme-post-content")
_SKIP = {"script", "style", "noscript", "nav", "header", "footer", "form", "svg"}
_BLOCK = {"p", "br", "li", "h1", "h2", "h3", "h4", "div", "tr"}
_VOID = {"br", "img", "hr", "meta", "link", "input", "source"}
MAX_CHARS = 20000


class _TextExtractor(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.stack = []  # (tag, is_content, is_skip, is_first_article)
        self.content_parts = []
        self.article_parts = []
        self.body_parts = []
        self.articles_seen = 0
        self.content_found = False
        self.content_embeds = []  # frame URLs inside the content block
        self.article_embeds = []  # frame URLs inside the first <article>
        self.content_links = []  # link URLs inside the content block
        self.article_links = []  # link URLs inside the first <article>

    def _in(self, index):
        return any(entry[index] for entry in self.stack)

    def handle_starttag(self, tag, attrs):
        classes = dict(attrs).get("class") or ""
        is_content = any(c in classes.split() for c in _CONTENT_CLASSES)
        # Only the first <article> is the post: later ones are usually teasers of other episodes.
        is_first_article = tag == "article" and self.articles_seen == 0
        if tag == "article":
            self.articles_seen += 1
        self.content_found = self.content_found or is_content or is_first_article
        if tag in _BLOCK:
            self._add("\n")
        if tag not in _VOID:
            self.stack.append((tag, is_content, tag in _SKIP, is_first_article))
        attributes = dict(attrs)
        url = attributes.get("src") or attributes.get("data-src")
        if url and tag in ("iframe", "embed"):
            if is_content or self._in(1):
                self.content_embeds.append(url)
            if is_first_article or self._in(3):
                self.article_embeds.append(url)
        href = attributes.get("href")
        if href and tag == "a":
            if self._in(1):
                self.content_links.append(href)
            if self._in(3):
                self.article_links.append(href)

    def handle_endtag(self, tag):
        for i in range(len(self.stack) - 1, -1, -1):
            if self.stack[i][0] == tag:
                del self.stack[i:]
                break
        if tag in _BLOCK:
            self._add("\n")

    def handle_data(self, data):
        self._add(data)

    def _add(self, text):
        if self._in(2):
            return
        self.body_parts.append(text)
        if self._in(1):
            self.content_parts.append(text)
        if self._in(3):
            self.article_parts.append(text)


def _clean(text):
    lines = [re.sub(r"[ \t ]+", " ", line).strip() for line in text.splitlines()]
    return "\n".join(line for line in lines if line)


def post_notes(html, limit=MAX_CHARS):
    """(notes, found): the post content only, capped at MAX_CHARS: the entry-content block, or else the first
    <article>. found tells whether the page had such a block at all (a challenge or error page has none).
    Notes are empty when not found: the rest of a page (sidebars, teasers of other episodes) must never be
    summarised as Tom's words."""
    parser = _TextExtractor()
    parser.feed(html)
    content = _clean("".join(parser.content_parts)) or _clean("".join(parser.article_parts))
    return content[:limit], parser.content_found


def post_embeds(html):
    """Embedded frames (iframe/embed) of the post block only, the same block as post_notes. Only an embed counts as
    the episode's video (#40): a plain link, in the post or elsewhere on the page, may be another episode or clip."""
    parser = _TextExtractor()
    parser.feed(html)
    return parser.content_embeds or parser.article_embeds


def post_links(html):
    """Link URLs (<a href>) of the post block only, the same block as post_notes, in page order."""
    parser = _TextExtractor()
    parser.feed(html)
    return parser.content_links or parser.article_links


def extract_notes(html):
    return post_notes(html)[0]


def extract_text(html):
    """All visible text of an HTML fragment, e.g. a feed item's description."""
    parser = _TextExtractor()
    parser.feed(html)
    return _clean("".join(parser.body_parts))[:MAX_CHARS]
