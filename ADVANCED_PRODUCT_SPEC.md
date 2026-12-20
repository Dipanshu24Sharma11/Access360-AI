# Access360 AI — Advanced product specification

This document defines the advanced product target and separates existing prototype functions from work that still needs engineering and testing.

## Product principles
- Voice-first, Hindi and English, with large high-contrast controls and TalkBack support.
- User-controlled microphone and camera. Show clear foreground indicators and stop controls.
- Local processing first where practical; explain when a feature sends data to an online provider.
- Never claim reliable navigation, collision prevention, distance measurement or road-crossing safety.
- Calls, messages and emergency actions require explicit user confirmation.

## Current prototype baseline (verify on a physical device)
The current source includes CameraX, ML Kit object detection, text recognition and barcode scanning, Android TextToSpeech, Android SpeechRecognizer, a wake-phrase service prototype, selected-image OCR/QR, and Android dialler/contact hand-offs. These are code-level capabilities, not a guarantee that every phone/provider supports them reliably.

## Advanced roadmap

### A. Conversational voice assistant
- Replace one-shot voice command flow with a conversation controller and clear listening/speaking states.
- Support interruption ("stop", "repeat", "Hindi/English") and explicit end-session control.
- Add optional Gemini multimodal requests only after consent, network/error handling, quotas and secure credential architecture are in place.
- Do not embed a production Gemini API key in a distributable APK. A key in an APK can be extracted. A backend proxy is safer but may have hosting cost; therefore online Gemini is optional, not required for the zero-budget build.
- Wake phrase: current SpeechRecognizer loop is a prototype, not a robust low-power hotword engine. Evaluate an offline dedicated wake-word model; always provide a visible notification, stop action and battery disclosure.

### B. Vision and reading
- Keep on-device ML Kit labels and OCR as baseline.
- Add image capture on user command, OCR language selection, text block navigation and repeat/slow speech.
- Add scene summary with uncertainty language; do not present labels as precise object location or distance.
- Add document mode: crop/deskew, read headings/paragraphs, pause/resume and repeat.
- Add barcode/QR readout with safe handling: speak decoded text, never auto-open links or initiate payments.

### C. Screen accessibility
- Use Android AccessibilityService only for user-enabled assistive reading and navigation support, with a clear disclosure screen.
- Respect secure windows and apps that prevent capture. Do not bypass protected content.
- Use MediaProjection only after Android's system consent flow for user-requested screen sharing/captioning; stop promptly when session ends.
- Avoid collecting or storing screen content by default.

### D. Phone and communication
- Contact lookup after runtime permission; resolve ambiguous names by speaking choices.
- Open Android dialler for user confirmation. No silent calls.
- Prepare SMS or messaging drafts for review; no silent sending.
- SOS: user-configured trusted contact, confirmation, and dialler hand-off. Clearly label local emergency number availability; never promise emergency dispatch.

### E. Accessibility and reliability
- TalkBack semantics, logical focus order, large text support, high contrast and reduced motion.
- Hindi/English language switch; use installed TTS voices and report missing language data.
- Handle denied permissions, unavailable speech recognizer, no network, camera busy and low battery gracefully.
- Add unit tests for command parsing and UI state; add physical-device test evidence for camera, microphone, TTS and calls.

## Release gates
1. Build succeeds in GitHub Actions.
2. APK installs and launches on the target phone.
3. Every feature shown in a demo passes the physical-device checklist.
4. Permissions and data handling are explained in-app and in README.
5. No unsupported claims about collision avoidance or independent navigation.
6. Gemini remains disabled unless credentials and privacy handling are configured safely.

## Current status
This is a product specification and engineering backlog. It does not mean every roadmap item is implemented. The submission should call the app an experimental accessibility prototype until release gates are passed.
