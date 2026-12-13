# 0006: No API keys in the app; "Ask in Claude" is a share intent

Date: 2026-12-13 · Status: accepted

## Context
The owner wants to ask follow-up questions about an episode or a stock, using their own Claude subscription, without storing an API key on the phone.

## Decision
The app never calls the Claude API and holds no API keys at all. "Ask in Claude" (phase 2) builds a prompt (episode summary, the stock, the owner's question; positions only when the owner ticks that) and hands it to the Claude Android app with an `ACTION_SEND` intent, falling back to copy-to-clipboard and opening the app.

## Consequences
Nothing leaves the phone until the owner presses send in Claude. No key to leak or rotate. The answer lives in the Claude app, not in this app.
