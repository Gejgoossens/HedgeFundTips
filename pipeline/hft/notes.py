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
        self.stack = []  # (tag, is_content, is_skip)
        self.content_parts = []
        self.body_parts = []

    def _in(self, index):
        return any(entry[index] for entry in self.stack)

    def handle_starttag(self, tag, attrs):
        classes = dict(attrs).get("class") or ""
        is_content = tag == "article" or any(c in classes for c in _CONTENT_CLASSES)
        if tag in _BLOCK:
            self._add("\n")
        if tag not in _VOID:
            self.stack.append((tag, is_content, tag in _SKIP))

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


def _clean(text):
    lines = [re.sub(r"[ \t ]+", " ", line).strip() for line in text.splitlines()]
    return "\n".join(line for line in lines if line)


def extract_notes(html):
    """Text of the post content only (article / entry-content), capped at MAX_CHARS. Empty when not found:
    the rest of a page (sidebars, teasers of other episodes) must never be summarised as Tom's words."""
    parser = _TextExtractor()
    parser.feed(html)
    return _clean("".join(parser.content_parts))[:MAX_CHARS]


def extract_text(html):
    """All visible text of an HTML fragment, e.g. a feed item's description."""
    parser = _TextExtractor()
    parser.feed(html)
    return _clean("".join(parser.body_parts))[:MAX_CHARS]
