# Repository Integration Evidence — Aiko

Date: 2026-12-19. Rule applied: use provided repos for real, no imitation,
no fake completion. Each repo was cloned and inspected (README, license,
build files, structure).

| Repository | Actual integration | Files changed | Build tested | Runtime tested |
|---|---|---|---|---|
| Capsular (github.com/AyushHarinkhede/Capsular) | No — blocked, see below | None | No | No |
| sfc-jarvis (github.com/sejan999/sfc-jarvis) | No — studied, not integrated (license + platform) | None | No | No |
| stream-chat-android-ai (github.com/GetStream/stream-chat-android-ai) | No — studied, not integrated (proprietary + deprecated) | None | No | No |

## Capsular — unable to integrate in this attempt (blocker, needs approval)

- License: Apache-2.0 stated in README ("Copyright 2026 Ayush Harinkhede,
  Licensed under the Apache License, Version 2.0"); no separate LICENSE file.
- Structure: single Android **app** module (`settings.gradle.kts` includes
  only `:app`, namespace `com.example.capsulebar`, compileSdk/targetSdk 36,
  minSdk 24). There is **no library module and no published dependency**
  (no Maven/JitPack artifact declared), so integration would mean vendoring
  its source files into Aiko with license + attribution.
- Blocker: the cloned repo failed this VM's execution-risk check. Per system
  policy its files may not be copied into the project, built, or imported
  without Han's explicit approval to process that code anyway.
- What was attempted: clone + plain-text inspection of README/build files.
  No code was copied; the existing capsule in Aiko remains our own
  implementation (behavior-inspired, credited in-app) — **not** Capsular code,
  and not claimed as integration.
- To proceed: Han approves processing Capsular source; then vendor the
  capsule components (state manager + pill composables + overlay service
  parts), adapt to Engine states, keep Apache-2.0 attribution, rebuild.

## sfc-jarvis — studied, not integrated (lawful blocker)

- License: **none** (no LICENSE file; pubspec `publish_to: "none"`).
  No license = no legal right to copy/reuse its code.
- Platform: Flutter/Dart (`flutter_bloc`, `speech_to_text`, `flutter_tts`,
  `google_generative_ai`), not native Kotlin/Compose. Integrating would mean
  embedding a Flutter engine or rewriting — a rewrite is exactly the
  imitation the rule forbids.
- Used only as behavior reference in v2.1 (breathing orb, state rings).
  No code used.

## stream-chat-android-ai — studied, not integrated (lawful blocker)

- License: proprietary Stream.io Source Code License Agreement — use only
  for current Stream customers, not open source.
- Status: README banner: "legacy repository. It is deprecated. Do not start
  new projects with stream-chat-android-ai."
- Components (StreamingText, AITypingIndicator, ChatComposer,
  SpeechToTextButton) are tied to Stream Chat SDK + a Stream account/API.
- No code/dependency used.
