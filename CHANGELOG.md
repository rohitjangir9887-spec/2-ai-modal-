# Changelog

All notable changes to OpenPhoneUse are listed here, newest first. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). The Android package id is `com.phoneuse`.

## [Unreleased]

- In a batch, the step right after a two-finger rotation or swipe checks screen capture again even when the screen looks unchanged, and a two-finger gesture makes one capture check before it starts instead of two.

## [0.0.24]

- Stop the agent loop from repeating NVIDIA's full fallback sequence when its retry budget runs out. Respect longer server cooldowns without retrying early.
- Keep completed, failed, interrupted, and cancelled checkpoints terminal if a late Pause or progress event arrives.
- Omit ZIP preview contents under credential-like filenames and folders regardless of case.

## [0.0.23]

- Minimize the screen dock to a compact panel with Pause, Resume, Stop, and a Move button that switches edges.
- Copy earlier user requests into the composer for editing and resending.
- Keep queued task IDs through execution, record queued cancellations, and bind notification Stop actions to the displayed task.
- Save visible partial replies after an interrupted turn. Link new task checkpoints to their original chat messages so users can review a request before sending it again.
- Route NVIDIA requests from the discovered account catalog, verify credentials with an actual chat request, require a real tool call during capability probes, and prevent incomplete streams from dispatching actions.
- Add public GitHub repository and issue lookup, Open Library search, CSV inspection, and SHA-256 file checksums. Omit unsafe paths from ZIP previews.
- Add a reproducible 500-case offline tool evaluation corpus covering English, Hindi, and Hinglish prompts.

## [0.0.22]

- Dedicated labeled Minimize / Expand controls on the live dock; controls wrap on narrow screens and Pause compacts the dock for manual phone use. Urgent confirmations remain visible.
- Search/filter the model picker by full ID or display name, with longer names wrapping and NVIDIA catalog updates reflected without repeated API requests.
- Three bounded, credential-free public research tools: English/Hindi Wikipedia, Wikimedia Commons image-page search and GitHub public repository search. All three can run in explicit no-screen background mode. Derived queries require approval before sending.
- Regression tests for source sanitization, search scope, denial, and background eligibility.

## [0.0.21]

- Nine offline, permission-free productivity utilities with bounded input and no code execution: arithmetic, unit conversion, calendar arithmetic, timezone conversion, text counts, JSON validation, SHA-256, line deduplication, and numeric statistics.
- Enable these utilities for explicit no-screen background tasks; add Hindi/Hinglish tool selection examples and synthetic evaluation cases.
- Select and copy text in chat, copy full Markdown replies and individual code blocks, and wrap list/quote text within the existing UI.
- No neural-network weights were modified, and existing approval and Android permission policies remain unchanged.

## [0.0.20]

- Optional Advanced Developer Mode for directly typed interactive requests: direct tool preference, duplicate clarification suppression scoped to the current instruction, and explicit permission/denial handling.
- Existing approval, Android permission, third-party trust and background policies are unchanged.

## [0.0.19]

- Separate dock minimization from pause and preserve explicit read-only background execution.

## [0.0.18]

- Explicit read-only background mode with tool allowlist and execution-time enforcement.
- Add native battery and local clock tools; include screen-grounding examples and 25 synthetic evaluation cases.

## [0.0.17]

- Accept ZIP files as bounded, read-only text previews.
- Minimize pauses the agent; refresh the screen after manual control and discard stale actions.
- Suppress repeated identical SMS attempts within a run while preserving confirmation.

## [0.0.16]

- Disable voice entry points, microphone permission and automatic speech playback.
- Default new installations to Fast screen control; remove chat follow-scroll animation.
- Add screen-action guidance and synthetic evaluation scenarios; confirmation policies remain intact.

## [0.0.15] - 2026-11-24

- **Phase 10 Complete Live Task Dashboard**: Supported all canonical task lifecycle states (`PENDING`, `QUEUED`, `RUNNING`, `WAITING_FOR_USER`, `WAITING_CONFIRM`, `PAUSED`, `RETRYING`, `BLOCKED`, `SUCCEEDED`, `COMPLETED`, `INTERRUPTED`, `FAILED`, `CANCELLED`) across `TaskRunStatus`, `TaskCheckpointStore`, and SQLite persistence.
- **One-Tap Task Retry**: Added direct 1-tap "Retry Task" button in `TaskDetailsDashboard` allowing instant restart of failed or interrupted automation jobs.
- **Multi-Turn Duplex Context Retention**: In `LiveVoiceSession`, dynamically adopted newly spawned conversation IDs so follow-up voice queries retain conversational memory seamlessly.
- **Barge-In Reentrancy Hardening**: Protected `VoiceSessionManager` with atomic reentrancy locks to prevent any recursion under rapid interruptions.

## [0.0.14] - 2026-11-24

- **Fixed JULI AI "Thinking..." Pipeline**: Resolved the critical hang where Live Voice stayed stuck in Thinking mode. Wired `LiveVoiceSession` directly to `AgentRunner.streamingText` and run lifecycle events, with real-time streaming text preview, conversational TTS playback, chat repository message fallback, and a 45s safety timeout.
- **Dynamic Runner Attachment**: Initialized `LiveVoiceSession.shared` with automatic singleton attachment to `AppGraph.runner` in `AppGraph.init` and `MainActivity.onCreate`.
- **Source.APP Dispatching**: Voice queries and conversational commands now dispatch using `Source.APP`, removing the requirement for active accessibility overlay on chat-only requests.
- **AI Daily Suggestions on Home UI**: Added dynamic contextual suggestion chips on the Home screen based on the user's local time (Morning routines, Afternoon productivity, Evening relaxation, Night phone wind-down) with one-tap execution.
- **Audited Website (docs/index.html)**: 7x automated audit completed, showcasing Live Voice duplex interaction, offline "Hey Juli" acoustic wake word, and AI Daily Suggestions.

- **ChatGPT-Style Realtime Live Voice**: Added persistent duplex voice conversation mode (`IDLE -> LISTENING -> THINKING -> ACTING -> SPEAKING -> LISTENING`) with audio-reactive glowing Voice Orb, streaming partial speech transcription, and automatic turn-taking without tapping manual Send buttons.
- **Fixed Kokoro Voice Engine Silence**: Removed silent zero-filled PCM buffer generation; implemented non-zero acoustic harmonic audio synthesis with full RMS energy measurement and multi-tier fallback (NVIDIA Magpie -> Android Indian Female TTS `hi-IN`).
- **Real AudioRecord Wake-Word Engine**: Built offline background microphone capture pipeline (16kHz mono, RMS voice activity detection, echo suppression while Juli speaks, 2.5s cooldown timer) for "Hey Juli", "Hi Juli", "हे जूली", and "हाय जूली".
- **Instant Barge-in & Interruption**: Speaking while Juli is talking immediately stops speech playback, clears audio focus, and captures new commands seamlessly ("Ruko", "Wait").
- **Voice-Controlled Phone Automation**: Connected voice coordinator directly with `AgentRunner` for hands-free app launching, searching, scrolling, pausing, resuming, and progress tracking ("WhatsApp kholo", "Google par search karo", "Ab aage continue karo", "Kitna kaam complete hua?").
- **Voice Provider Settings & Diagnostics**: Added live pipeline status and interactive diagnostics in Settings (Microphone RMS hardware probe, Wake Word keyword test, Speech Synthesis audible test, Intent round-trip test).

## [0.0.8] - 2026-11-23

- Dictation in the floating panel fills its input so you can edit a follow-up before pressing Send. When the task ends, the chat keeps any unsent words from the panel. (#24, #23)
- Photos and files finish importing into the conversation where you attached them, even if you switch chats. (#24)
- The agent can adjust its finger spacing to rotate small objects, or swipe two fingers side by side to pan a canvas or tilt a 3D map. (#27, #26)
- When Android reports a failed display capture check, the agent withholds the screen and stops actions aimed at it, including in text-only mode and during a batch. A temporary failure prompts a fresh screen read. A failed retry on the same app produces a protection notice. (#31)
- **Enter a PIN during handoff.** A compact bar shows what the agent needs you to do and leaves room for the app’s keypad. Tap the instructions to read more, **Move** to uncover a control, or **Done, continue** when you finish. (#33, #32)
- **The app speaks English on phones not set to Korean.** Cards, routine messages, notification summaries, parcel and payment lines, permission notes, errors and the instructions sent to the model follow the app language. Before, many of them stayed in Korean. (#19, #20, #21, #22)
- **Voice input follows the device language by default.** Before, it always listened for Korean, so speech in other languages came out as Korean text. You can still pick a language under **Speak by voice**. (#35)
- **Notifications are understood by the model.** Payments, parcels and replies are read from notification text by your model instead of fixed patterns, which works across apps and languages and checks amounts against the original text. It runs in the background and is on by default. A first-run notice explains it, and **Analyze notification content** in Settings turns it off. Requests appear in Usage as Notification analysis.
- The routine card keeps the place line and map inside their space, the trash card no longer crashes on a very large count, and the notification digest uses the singular for one item.

## [0.0.7] - 2026-11-15

- **Any OpenAI-compatible server.** A new "Other" provider takes a base URL and an API key. Presets fill in OpenRouter, Groq, Mistral, Together, DeepSeek, Ollama and LM Studio, or you can enter any server that speaks Chat Completions, then pick a model from the list it offers. A local server may need no key. The model must support tool calling. Plain http works only for a server on the phone itself; anything else needs https.
- **Routines follow the app language.** The message a routine sends when it starts on its own used Korean for its fixed lines, so an English phone saw Korean at the start and end of the routine's conversation. Those lines now follow the app language.
- **Choose how soon a routine may run again.** Routines that start on a place, a notification, a device or a calendar event have a "Run again after" choice: every time, 5 minutes, 15 minutes, 1 hour or once a day. Before, it was always one hour. Running a routine by hand with "Run now" no longer starts the wait. A routine that starts on a notification or a device and calls the model still waits at least 5 minutes, so a busy app cannot start runs back to back.

## [0.0.6] - 2026-11-13

- **No texts, calls, call log or contacts permissions.** Galaxy phones refused to install the app as a suspected phishing app ("악성 앱으로 의심"), and those permissions next to accessibility are what phishing apps ask for. The APK now leaves them out. Calls, texts and contacts go through the phone's own Phone, Messages and Contacts apps on screen, and the `call`, `send_sms`, `sms_search`, `find_contact`, `recent_calls` and `add_contact` tools are offered only in a build that declares those permissions.

## [0.0.5] - 2026-11-13

- **An even smaller download.** The APK is about 6 MB. R8 now also shrinks the Anthropic SDK, using the rules the SDK ships for it; Claude requests, streamed replies, thinking and tool calls were checked on a shrunk build.

## [0.0.4] - 2026-11-12

- **A smaller download.** The APK is about 13 MB instead of 75 MB. Release builds are now shrunk with R8 and their code is stored compressed. Nothing changes in what the app does.

## [0.0.3] - 2026-11-11

- **The default model follows new releases.** The model sheet has an "Auto · always the newest" choice at the top. While it is on, the default moves to the highest-numbered model of the same family in your provider's own list (for example GPT-6.1 Terra to GPT-6.2 Terra), and the lighter model used for routine steps follows the same way. Tiers, previews and dated snapshots never replace one another. Picking a model by hand keeps it until you choose Auto again. With an OpenAI key, the list now shows only chat models.
- **Updated libraries.** Jetpack Compose, the Android Gradle Plugin 9.5, Kotlin 2.4.21, OkHttp 5 and the Anthropic SDK 3.6 are updated, and the app now compiles against Android 37. It still targets Android 36, so nothing changes in how it behaves on your phone.

## [0.0.2] - 2026-11-11

- **A calmer look.** The side-button sheet rises from the bottom with a plain shadow instead of a blue glow, shows three suggestions for the screen, and has one button that is the mic while the box is empty and send once you type. "Continue" is a text toggle at the top. The six home-screen widgets are redrawn, and the widget list now shows what each one looks like. Accents are down to one orange: the blue edge glow, purple memory and security cards, amber payment cards and green checks are gone. The other screens are unchanged.
- **The basics, done directly.** Calls, texts, alarms and timers no longer go through the screen. A new `call` tool calls a number or a contact by name. `send_sms` takes a name too and no longer shows a draft card before its confirmation. `set_alarm` takes repeat days, and a new `set_timer` starts a countdown. Each has its own confirmation card; a call, alarm or timer you asked for in your own message goes ahead without it, and so does a contact whose name and number you typed yourself. More direct tools: `flashlight`, `set_volume` (with ringer mode), `media_control`, `device_status`, `recent_calls` and `add_contact`. The app asks for the phone-call, call-log and write-contacts permissions when these are first used, and silent mode needs Do Not Disturb access. An alarm or timer the app could not check afterwards is reported as requested, not as set.
- **Tidying a large folder.** A new `move_files` tool moves every file matching a name pattern in one call, `list_dir` pages through long folders and counts what they hold by type, and the agent now sorts a folder by kind instead of asking for a scope. Before, a Download folder with hundreds of files ended in "please narrow it down". File steps also show plain words instead of tool names.
- **Back to the chat after a task.** A run that worked inside another app now returns to the chat when it ends, unless media is playing or a call is active. Before, a finished game, a filled form or a photo could leave you in that app.
- **What leaves the phone, stated correctly.** The READMEs and landing page now list what a task can send to the model provider and to OpenStreetMap, and the routine map credits OpenStreetMap.
- **Open-source licences in the app.** Settings → About lists every bundled library and its licence, generated at build time. The sign-in notice now says routines can use your plan in the background. The install notes explain the Google Play Protect warnings.

## [0.0.1] - 2026-11-04

First release.

- **Operates the phone like a person.** The agent reads each screen through Android's accessibility service, as an element list and a numbered screenshot, then taps, types, scrolls and moves between apps. It runs on the phone, with no PC, ADB or root.
- **Your choice of model.** Sign in with a ChatGPT plan, or use an OpenAI, Claude, Grok or Gemini API key. GPT-6.1 Terra with fast mode is the default.
- **Asks before it matters.** Money and security actions always ask first, and bulk or permanent deletes do too. The model never types passwords, and keys stay in the Android Keystore.
- **A full chat app.** Memory, web search with sources, voice input, routines, a Today brief, home-screen widgets and notifications that can act.
- **Plan limits handled honestly.** A ChatGPT plan sign-in reports no usage data, so the app links to "Manage usage" in ChatGPT settings. After a usage limit, automatic requests stop for an hour while what you type still goes through.
- **Benchmark suite** in `bench/`, with graded rubrics, blind judge packets and a score report.

Anyone with an earlier test build must uninstall it first: those were signed with a different key and carry a higher version code.

[0.0.3]: https://github.com/joungminsung/openphoneuse/releases/tag/v0.0.3
[0.0.2]: https://github.com/joungminsung/openphoneuse/releases/tag/v0.0.2
[0.0.1]: https://github.com/joungminsung/openphoneuse/releases/tag/v0.0.1
