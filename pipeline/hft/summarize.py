"""Ask Claude (Claude Code CLI on the owner's subscription) to turn show notes into episode JSON."""
import json
import re
import subprocess

from .store import PIPELINE_DIR
from .transcript import video_url


# No tools at all (an allowlist, not a denylist): no built-in tools, no MCP servers, no skills or slash commands.
# Checked against the pinned CLI 2.1.346 (`claude --help`).
NO_TOOLS_ARGS = ["--tools", "", "--strict-mcp-config", "--disable-slash-commands"]
OPTIONAL_FIELDS = ("theme", "horizon", "detail_nl", "quote", "timestamp")


class SummaryError(Exception):
    pass


# A summary point about the sources ("the show notes contain no details") instead of the episode (#41). Only "show
# notes": Tom himself never talks about them, while "transcript" can be real content (an earnings call transcript).
_ABOUT_SOURCES = re.compile(r"show\s*-?\s*notes", re.IGNORECASE)


def about_sources(data):
    """The title or summary points that talk about the sources rather than about what Tom said."""
    texts = [data.get("title_nl")] + list(data.get("summary_nl") or [])
    return [t for t in texts if isinstance(t, str) and _ABOUT_SOURCES.search(t)]


def build_prompt(item, notes, transcript=""):
    rules = (PIPELINE_DIR / "prompt.md").read_text(encoding="utf-8")
    prompt = (
        f"{rules}\n\n---\n\nepisode: {item.episode}\ndate: {item.date}\nurl: {item.url}\n"
        f"title: {item.title}\n\n<show_notes>\n{fence_safe(notes)}\n</show_notes>\n"
    )
    if transcript:
        prompt += f"\n<transcript>\n{fence_safe(transcript)}\n</transcript>\n"
    return prompt


def fence_safe(text):
    """Notes and transcripts are web text: keep them from closing a fence early."""
    return re.sub(r"<\s*(/?)\s*(show_notes|transcript)\s*>", r"(\1\2)", text, flags=re.IGNORECASE)


def parse_reply(text):
    """The JSON object in Claude's reply, tolerating a code fence or text around it."""
    start, end = text.find("{"), text.rfind("}")
    if start < 0 or end < start:
        raise SummaryError("no JSON object in Claude's reply")
    try:
        return json.loads(text[start : end + 1])
    except json.JSONDecodeError as e:
        raise SummaryError(f"invalid JSON from Claude: {e}") from e


def claude_cli(prompt, timeout=600):
    """Runs `claude -p` with the prompt on stdin. Needs CLAUDE_CODE_OAUTH_TOKEN in the environment."""
    try:
        result = subprocess.run(
            # No tools: the prompt contains untrusted web text, and the job only needs a text answer.
            ["claude", "-p", "--output-format", "text", "--max-turns", "1", *NO_TOOLS_ARGS],
            input=prompt,
            capture_output=True,
            text=True,
            timeout=timeout,
            check=False,
        )
    except subprocess.SubprocessError as e:  # includes TimeoutExpired
        raise SummaryError(f"claude did not finish: {e}") from e
    if result.returncode != 0:
        raise SummaryError(f"claude exited with {result.returncode}: {result.stderr.strip()[:500]}")
    return result.stdout


def summarize(item, notes, run=claude_cli, transcript="", vid=None):
    """Episode dict for [item]. Number, date and url always come from the feed, not from the model; video_url from
    the page (#40)."""
    data = parse_reply(run(build_prompt(item, notes, transcript)))
    if not isinstance(data, dict):
        raise SummaryError("Claude's reply is not a JSON object")
    data["episode"], data["date"], data["url"] = item.episode, item.date, item.url
    meta = about_sources(data)
    if meta:
        # Too little to go on (blocked transcript, post without notes): better no episode today than this (#41).
        raise SummaryError(f"summary describes the sources instead of the episode: {meta[0][:120]!r}")
    data.pop("video_url", None)
    if vid:
        data["video_url"] = video_url(vid)
    # An empty optional field means "none": drop it rather than fail the schema.
    lists = [data.get(key) for key in ("tickers", "sectors")]
    for entry in [e for items in lists if isinstance(items, list) for e in items]:
        if isinstance(entry, dict):
            for field in OPTIONAL_FIELDS:
                if entry.get(field) in ("", None):
                    entry.pop(field, None)
    for entry in [e for e in data.get("tickers") or [] if isinstance(e, dict)]:
        drop_unsourced(entry, notes, transcript)
    return data


_MARKER = re.compile(r"\[(\d{1,2}(?::\d{2}){1,2})\]")
_MARKS = str.maketrans({"\u2018": "'", "\u2019": "'", "\u201c": '"', "\u201d": '"', "\u2013": "-", "\u2014": "-"})
# A quote shorter than this ("No.") is found in almost any text, so it proves nothing.
MIN_QUOTE_CHARS = 15
MAX_QUOTE_CHARS = 300  # as in episode.schema.json


def _plain(text):
    """Lower case, one kind of quote mark and dash, single spaces: how a copied sentence is compared to its sources."""
    return " ".join(text.lower().translate(_MARKS).split())


def _quote_time(quote, transcript):
    """The [m:ss] of the transcript paragraph where [quote] starts, or None when the transcript doesn't have it."""
    parts = _MARKER.split(transcript)  # ["", "0:00", text, "0:31", text, ...]
    starts, joined = [], ""
    for i in range(1, len(parts) - 1, 2):
        starts.append((len(joined), parts[i]))
        joined += _plain(parts[i + 1]) + " "
    at = joined.find(quote)
    if at < 0:
        return None
    return [time for offset, time in starts if offset <= at][-1]


def drop_unsourced(entry, notes, transcript=""):
    """A quote or timestamp is shown as Tom's own words and place in the video, so it must come from the sources:
    the model may only copy them. A quote must appear in the notes or the transcript, else it is dropped. A quote
    found in the transcript sets the timestamp to its paragraph; with a transcript, no other timestamp is kept. Without
    a transcript a timestamp must appear in the show notes (which list topic times)."""
    quote = entry.get("quote")
    quote_time = None
    if isinstance(quote, str):
        plain = _plain(quote).strip(" \"'")
        fits = MIN_QUOTE_CHARS <= len(plain) and len(quote) <= MAX_QUOTE_CHARS
        quote_time = _quote_time(plain, transcript) if transcript and fits else None
        if not fits or (quote_time is None and plain not in _plain(_MARKER.sub(" ", notes))):
            entry.pop("quote")
    if quote_time:
        entry["timestamp"] = quote_time
        return
    timestamp = entry.get("timestamp")
    if not isinstance(timestamp, str):
        return
    if transcript:
        # With a transcript, only a verified quote can say where in the video it is (handled above).
        entry.pop("timestamp")
    elif not re.search(rf"(?<![\d:]){re.escape(timestamp.strip())}(?![\d:])", notes):
        entry.pop("timestamp")
