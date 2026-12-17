"""YouTube transcript of an episode (#40): Tom's own words, with times, as a second source next to the show notes.

Best effort. YouTube often blocks transcript requests from cloud runners; then the episode is summarised from the
show notes alone, as before.
"""
import re

_VIDEO_ID = re.compile(
    r"(?:youtube(?:-nocookie)?\.com/(?:embed/|watch\?v=|live/|shorts/|v/)|youtu\.be/)([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])"
)
# A one-hour episode is roughly 60,000 characters; this keeps even a long one whole and the prompt bounded.
MAX_CHARS = 120_000
PARAGRAPH_SECONDS = 30


def video_id(html):
    """The first YouTube video the page embeds or links to, or None."""
    match = _VIDEO_ID.search(html or "")
    return match.group(1) if match else None


def video_url(vid):
    return f"https://www.youtube.com/watch?v={vid}"


def clock(seconds):
    """12:34 or 1:02:03, as YouTube shows times."""
    total = int(seconds)
    hours, minutes, secs = total // 3600, total % 3600 // 60, total % 60
    return f"{hours}:{minutes:02d}:{secs:02d}" if hours else f"{minutes}:{secs:02d}"


def as_text(snippets):
    """Caption snippets [(start seconds, text)] as paragraphs of about PARAGRAPH_SECONDS, each starting with its
    time: "[12:34] ...". Capped at MAX_CHARS."""
    paragraphs, start, words = [], None, []
    for begin, text in snippets:
        text = " ".join(str(text).split())
        if not text:
            continue
        if start is not None and begin - start >= PARAGRAPH_SECONDS:
            paragraphs.append(f"[{clock(start)}] {' '.join(words)}")
            start, words = None, []
        if start is None:
            start = begin
        words.append(text)
    if words:
        paragraphs.append(f"[{clock(start)}] {' '.join(words)}")
    return "\n".join(paragraphs)[:MAX_CHARS]


def youtube_snippets(vid):
    """English captions of a video as [(start seconds, text)]. Raises when YouTube has none or refuses."""
    from youtube_transcript_api import YouTubeTranscriptApi  # only the cloud pipeline needs it

    fetched = YouTubeTranscriptApi().fetch(vid, languages=("en", "en-US", "en-GB"))
    return [(snippet.start, snippet.text) for snippet in fetched]


def transcript_for(vid, fetch=youtube_snippets, log=print):
    """The transcript text, or "" when there is none. Never raises: the notes alone are still a summary."""
    if not vid:
        return ""
    try:
        text = as_text(fetch(vid))
    except Exception as e:  # noqa: BLE001 - any failure (blocked, no captions, network) means "notes only"
        log(f"  no transcript for video {vid} ({type(e).__name__}); using the show notes only")
        return ""
    log(f"  transcript: {len(text)} characters")
    return text
