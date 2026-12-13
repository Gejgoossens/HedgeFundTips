# 0008: Distribution through GitHub releases and Obtainium

Date: 2026-12-13 · Status: accepted

## Context
One user, no Play Store account wanted. PhoNoMo already ships this way.

## Decision
Every merge to `main` publishes a debug APK as a GitHub pre-release (`preview-<n>`), signed with the fixed `app/debug.keystore` in the repo so each build installs over the last. Tagged `vX.Y.Z` releases are signed with a release key from secrets. Obtainium on the phone installs both.

## Consequences
The debug key is public, which is acceptable for a personal test build. Release signing needs the four `SIGNING_*` secrets.
