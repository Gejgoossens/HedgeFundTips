# 0009: YouTube transcript as a best-effort second source

## Context

The show notes on the website are short. The owner wants fuller detail per stock (#38) and asked to use the whole
YouTube transcript of each episode (#40). YouTube has no official transcript API for videos you don't own; the
usual way is the unofficial `youtube-transcript-api` library, which reads the captions the player loads. YouTube
often blocks such requests from cloud IP ranges, including GitHub's runners.

## Decision

- The cloud pipeline fetches the English automatic transcript with `youtube-transcript-api` (pinned), for the
  YouTube video embedded in the episode's post. The app never contacts YouTube; it only opens a `youtube.com/watch`
  link outside the app, like the show notes link.
- It is best effort: no video, no captions, a block or a library break all mean "summarise from the notes only",
  never a failed episode.
- Text that the app shows as Tom's own (a quote) or as a place in the video (a timestamp) must literally come from
  the sources; the pipeline drops what it can't find and takes a quote's time from its transcript paragraph.
- Re-summarising older episodes takes over only the new detail fields, so published sentiments and notes (and the
  view-change history built on them) never change.

## Consequences

- When YouTube blocks the runner, episodes get detail from the notes only; the log says "no transcript for video".
  The library supports a proxy if that turns out to be permanent; that would need a secret and a new issue.
- A library update may be needed when YouTube changes its player. The pin makes such a change deliberate.
