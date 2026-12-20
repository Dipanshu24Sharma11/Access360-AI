# Access360 AI — Implementation Plan

Status: planning document only. This file records the selected feature scope; it does not claim these features are implemented.

## Product goals
Build an Android accessibility and communication assistant for the existing Kotlin app. Start with Hindi/English UI and voice flows, then expand multilingual support where tested models/providers permit. Keep permission prompts clear, microphone/capture indicators visible, and user confirmation required before consequential communication actions.

Target test device: Samsung Galaxy M01s, Android 11, 3 GB RAM. Keep the app lightweight; do not assume large on-device speech or language models will fit or run smoothly.

## Existing baseline
- Single-activity Kotlin app (MainActivity.kt).
- CameraX preview/analysis; ML Kit text recognition, generic object detection and barcode scanning.
- User-started microphone captions in LiveCaptionService.kt.
- Android AccessibilityService screen reader.
- Contact lookup/dialer handoff, WhatsApp message handoff, SOS dialer flow and basic medication reminders.
- GitHub Actions debug APK build.

Current limitations:
- Existing captions use Android SpeechRecognizer on the microphone; they do not capture YouTube or other apps' internal audio.
- Current recognizer restarts after callbacks/errors. Repeated tones may originate from the device speech-recognition provider. Diagnose provider/device behaviour and prevent rapid restart loops; app-side suppression of system tones is not guaranteed.
- The app is not an always-listening assistant. Camera and microphone must never run covertly.
- Generic object detection is not safe obstacle navigation or depth estimation.

## Proposed architecture
Refactor incrementally; avoid putting every feature into MainActivity.

Suggested packages:
- ui/: accessible dashboard, settings, caption overlay controls and history screens.
- voice/: command parser, recognizer adapter, TTS adapter and command history.
- captions/: microphone caption service, playback-capture service, language routing, caption store and overlay window.
- communication/: contacts, call/SMS intents, WhatsApp/Telegram handoff and notification reader.
- vision/: CameraX pipeline, OCR, barcode, colour estimation and scene description.
- accessibility/: screen reader and notification accessibility integration.
- reminders/: medicine and calendar reminders.
- assistant/: summaries, word meanings, translation and web/weather adapters.
- data/: preferences and local history repositories.

Use provider interfaces for speech recognition, translation, summarization and weather so online and on-device implementations can be swapped. Store only what the user explicitly chooses to save. Keep audio buffers transient; do not save raw audio by default.

## Feature-to-implementation map

### Communication
- WhatsApp Messages: Android intents/deep links to open a chat with prefilled text; user reviews and sends. No silent sending claim.
- SMS Messages: open the system SMS composer; user reviews and sends.
- Voice Calling: resolve a contact with permission, then open the system dialer; user confirms.
- WhatsApp Chat Reading: start with user-shared/exported text or supported notification previews. Do not scrape private app databases or bypass app protections.
- Telegram Support: supported Telegram share/open intents; reading limited to notifications or content the user explicitly shares.
- AI Message Replies: draft suggestions; user reviews before sending.
- Message Translation: translate user-supplied text and show original plus translation.
- Missed Call Alerts: investigate notification-listener alerts first. Call-log access is sensitive and may be restricted by Android distribution policies.

### Voice assistant
- Hindi/English commands first; add other languages only where the selected recognizer supports them.
- Multilingual input through a provider adapter; show active language and allow manual selection.
- App opening through launcher intents and package visibility declarations.
- Phone settings shortcuts open the relevant Android Settings screen; do not promise direct control of protected settings.
- Command history stored locally with clear-history control.
- Confirmation prompts for calls, messages, SOS and other consequential actions.
- Background voice command mode must be explicitly started, show a persistent foreground notification, provide a stop control and respect microphone permission. A wake word is optional research, not assumed.

### Captions and translation
- Keep microphone captions and internal playback captions as separate modes.
- Fix current restart behaviour: inspect error codes, use bounded backoff, do not restart after stop/cancel/client errors, debounce duplicate partial results, and test whether tones originate from the system recognizer.
- Floating captions: request overlay permission with an explanation; provide movable/resizable window with pause, resume and close controls.
- Internal app audio: Android AudioPlaybackCapture (API 29+) with MediaProjection user consent and RECORD_AUDIO. Capture only supported playback usages and only when the source app permits capture. DRM/protected apps and some players will not be capturable.
- Automatic language detection with manual override.
- Dual subtitles, live translation, speaker labels, sound-event labels, caption history and export are separate pipeline features.
- Offline captions: benchmark small on-device ASR models for memory, speed and language coverage on the M01s before choosing one. Do not promise every language offline.
- Speaker identification uses temporary neutral labels (Speaker 1, Speaker 2), not real-person identification.
- Sound-event captions require a separate audio classifier; speech recognition alone cannot detect these reliably.

### Vision and reading
- Keep CameraX and ML Kit as the baseline for OCR and barcode.
- Add colour estimation with lighting/white-balance caveats.
- Scene description may use local lightweight models or an optional user-enabled online service; never embed secret API keys in the APK or repository.
- Document reader: capture/import, OCR, reading order, language selection and TTS.
- Screen reader: preserve Android AccessibilityService consent and exclude password/editable sensitive fields.
- Notification reader: explicitly enabled NotificationListenerService, per-app filters and sensitive-preview controls.
- Object recognition remains descriptive only; no safety claims for stairs, roads, drop-offs or obstacle distance.

### Daily life
- Medicine reminders: local scheduled notifications; reminder only, not medical/dose advice.
- Calendar reminders: Calendar intents/provider with user consent and event confirmation.
- Voice notes and shopping lists: local storage with edit/delete/export controls.
- Weather and web search: network-dependent provider adapters; show offline/unavailable state.
- Navigation shortcuts: open a navigation app with a destination supplied/confirmed by the user. Do not claim the app itself provides safe navigation.

### AI assistant
- Question answering, word meaning and text/video-summary workflows require a language model or online service.
- Summarize only user-provided text, captions or supported content; do not claim direct access to arbitrary video streams.
- Context-aware commands use a small allow-listed intent set and ask confirmation for consequential actions.
- Web search and weather are explicitly online features.
- Keep provider credentials out of client APKs and GitHub. Any hosted backend must be managed by an authorized adult/organization and comply with provider terms.

## Delivery phases

### Phase 0 — Stabilize current app
1. Build and install the current baseline on the Samsung M01s.
2. Reproduce the repeated caption tone; record Android version, speech provider and callback/error sequence.
3. Fix restart loops and duplicate caption updates.
4. Add clear permission explanations, stop states and service notifications.
5. Regression-test camera, OCR, QR, screen reader, reminders, dialer and WhatsApp handoff.
Exit criteria: no crash, stop reliably stops capture, no rapid restart loop, and current features pass device tests.

### Phase 1 — Communication foundations
1. Extract communication actions from MainActivity.
2. Add SMS composer, contact dialer, WhatsApp and Telegram handoffs.
3. Add local command history and confirmation UI.
4. Add notification-listener setup and privacy filters.
5. Add draft-only AI reply and message translation interfaces.
Exit criteria: user always sees and confirms final call/message action; unsupported apps show a clear fallback.

### Phase 2 — Floating captions
1. Build overlay permission/onboarding and movable caption window.
2. Add MediaProjection consent flow and playback-capture service for API 29+.
3. Add explicit source mode: microphone or internal playback.
4. Add pause/resume/stop and projection-revoked handling.
5. Test YouTube and several non-protected media apps; document unsupported cases.
Exit criteria: captions appear over another app only after user consent; stop/revocation ends capture immediately.

### Phase 3 — Multilingual caption pipeline
1. Benchmark candidate ASR engines/models on the M01s.
2. Add language identification and manual override.
3. Add translation and dual subtitle layout.
4. Add caption history/export.
5. Evaluate speaker diarization and sound-event models separately.
6. Add offline language packs only after measured memory/performance tests.
Exit criteria: publish a tested language matrix (online/offline, performance, limitations); do not label untested languages as supported.

### Phase 4 — Vision and accessibility expansion
1. Add document workflow and colour estimation.
2. Improve scene descriptions while retaining safety disclaimers.
3. Add notification reader with per-app privacy controls.
4. Test TalkBack compatibility and large-text layouts.

### Phase 5 — Daily-life and AI modules
1. Add calendar, voice notes and shopping lists.
2. Add weather and web search adapters.
3. Add text/caption summarization and word meanings.
4. Add context-aware allow-listed commands with confirmation.

## Permissions and privacy checklist
Request permissions only when the corresponding feature is first used. Explain why before Android's prompt. Likely permissions include camera, microphone, notifications, contacts, overlay, MediaProjection consent and notification-listener access. Calendar and call-log permissions need separate policy review. Never collect credentials, message databases or raw audio unnecessarily. Provide stop, revoke, clear-history and uninstall-safe behaviour.

## Test matrix
- Devices: Samsung Galaxy M01s / Android 11 first; later a newer Android device.
- Languages: test each language individually; distinguish recognition, translation, TTS and offline availability.
- Captions: microphone mode, playback mode, overlay on/off, source app blocks capture, projection revoked, incoming call, screen lock, low memory and battery saver.
- Communication: app installed/missing, contact not found, permission denied, cancel before send/call, notification hidden.
- Accessibility: TalkBack, large font, high contrast and portrait/landscape where supported.
- Reliability: repeated start/stop, process recreation, no network, low storage and app background/foreground.
- Release gate: successful CI build plus hands-on tests. A successful build alone is not proof that every feature works.

## Current implementation status
Only the existing baseline described above is implemented. All newly selected features in this plan remain planned until coded, built and tested on a physical device.
