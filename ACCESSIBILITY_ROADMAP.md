# Access360 AI — Accessibility Feature Roadmap

Access360 AI aims to be a free, privacy-conscious Android companion for people with visual or hearing disabilities. Features are added in tested stages; a feature is not considered complete until it works on a real device and has an accessible fallback.

## Visual accessibility

### Core / near-term
- Live scene descriptions with on-device image labels.
- Read printed text from the camera and selected photos (OCR).
- Speak detected text and scene descriptions in Hindi and English.
- Large, high-contrast controls, TalkBack-friendly labels, simple navigation.
- Voice commands to start/stop assistance, repeat information, and switch language.
- Adjustable speech rate, volume guidance, and quiet-mode controls.
- Haptic confirmation for important app-state changes.

### Planned
- Read QR codes and common barcodes.
- Read documents with page capture, text cleanup, and read/pause/resume controls.
- Detect common everyday objects and announce only useful changes to avoid speech overload.
- Identify currency notes only if a reliable, locally testable model is available; always ask the user to verify.
- Describe doors, signs, room labels, product packaging, and public information where confidence is sufficient.
- Save favourite places and user-created voice notes.
- Optional offline-first help/tutorial and onboarding.
- Accessible camera controls: torch toggle, capture, pause, and repeat.
- Customizable announcement frequency and privacy controls.

## Hearing accessibility

### Core / near-term
- Live speech-to-text captions using the device speech recognition service, when available.
- Large, high-contrast caption display with clear speaker/listening status.
- Flash and vibration alerts for selected in-app events, controlled by the user.
- Visual status indicators so the user can see when microphone listening is active.
- Adjustable caption text size and caption history for the current session.

### Planned
- Optional sound-event alerts (such as alarm, doorbell, knocking, or a baby crying) only after a tested on-device model is integrated.
- Speech-to-text language selection and punctuation improvements.
- Save/export captions only with explicit user action.
- Bluetooth hearing-device compatibility through standard Android accessibility/audio settings; do not claim custom hearing-aid functionality.
- Custom vibration patterns for different alert categories, where supported by the device.

## Shared accessibility and inclusion
- Hindi and English first; add more languages only after translation and speech testing.
- TalkBack and Android accessibility-service compatibility.
- Dynamic text sizing, scalable layouts, high contrast, and clear focus order.
- Haptic feedback, captions, and spoken feedback with user-controlled intensity.
- No account required for core use; no unnecessary collection of personal data.
- Explain microphone/camera use clearly and show persistent in-app listening/camera status.
- User-controlled permissions and immediate stop controls.

## Safety, privacy, and honest limitations
- This app is an assistive companion, not a replacement for a white cane, guide dog, trained mobility support, hearing aids, sign-language interpreters, or emergency services.
- Never announce that a route is safe, that an obstacle is absent, or that road crossing is safe.
- Camera left/centre/right means position inside the image only; it is not physical distance or navigation direction.
- Image labels, OCR, captions, and sound-event models can be wrong or delayed.
- Do not continuously record or save audio/video by default. Listening/camera features must be user-started, clearly indicated, and stoppable.
- Speech recognition may use an external Android service and may require internet; disclose this in the app.
- Sound-event detection must not be presented as emergency monitoring.
- Test with people with disabilities and accessibility specialists before public release.

## Delivery stages

1. **Reliable foundation:** permissions, camera/OCR, spoken output, basic voice commands, accessible controls, safety notice.
2. **Hearing support MVP:** live captions, listening indicator, adjustable caption size, optional flash/vibration alerts.
3. **Visual reading expansion:** QR/barcode, document reader, better object announcements, user controls.
4. **Optional intelligent alerts:** evaluate on-device sound-event models and additional languages.
5. **Validation:** test on multiple Android devices, low-light/noisy environments, TalkBack, different text sizes, and with supervised accessibility feedback.

A roadmap item is not a shipped feature until its code, device test, and limitations are documented.
