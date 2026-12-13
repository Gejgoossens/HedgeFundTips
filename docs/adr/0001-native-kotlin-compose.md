# 0001: Native Kotlin with Jetpack Compose

Date: 2026-12-13 · Status: accepted

## Context
One user, one Android phone (Fairphone 6). The owner already runs PhoNoMo, a native Android app with a working issue → agent PR → APK → Obtainium factory.

## Decision
Native Kotlin, Jetpack Compose, Material 3, minSdk 34, single `app` module. Hilt, Room, DataStore, WorkManager, Glance (widget, phase 3). OkHttp + kotlinx.serialization for the two network clients. Build setup, CI and agent configuration copied from PhoNoMo.

## Consequences
Agents and the owner work the same way in both repos. iOS and web are out of scope.
