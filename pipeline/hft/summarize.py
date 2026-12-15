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
        drop_unsourced(entry, f"{notes}\n{transcript}")
    return data


def _plain(text):
    """Lower case, one kind of quote mark and dash, single spaces, no [m:ss] transcript times: how a copied sentence
    is compared to its sources."""
    text = re.sub(r"\[\d{1,2}(?::\d{2}){1,2}\]", " ", text).lower().translate(str.maketrans({"\u2018": "'", "\u2019": "'", "\u201c": '"', "\u201d": '"',
                                                  "\u2013": "-", "\u2014": "-"}))
    return " ".join(text.split())


def drop_unsourced(entry, notes):
    """A quote or timestamp is shown as Tom's own words and place in the video, so it must be in the sources (show
    notes and transcript): the model may only copy them. Anything it made up or reworded is dropped."""
    plain_notes = _plain(notes)
    quote = entry.get("quote")
    if isinstance(quote, str) and _plain(quote).strip(" \"'") not in plain_notes:
        entry.pop("quote")
    timestamp = entry.get("timestamp")
    if isinstance(timestamp, str) and not re.search(rf"(?<![\d:]){re.escape(timestamp.strip())}(?![\d:])", notes):
        entry.pop("timestamp")
