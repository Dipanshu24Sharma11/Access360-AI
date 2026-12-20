# Access360 AI

**An Android accessibility assistant prototype** for the ATLAS Hackathon — TC3: Accessible Everything.

Team: Dipanshu Sharma and Anshul Pathania  
School: PM SHRI GMSSS BEHDALA  
Languages: Hindi and English  
Platform: Android

## Features in this prototype

- **Live camera scene labels:** uses the rear camera and on-device ML Kit image labelling while assistance is active.
- **Camera-view position cues:** when ML Kit supplies a bounding box, describes whether a label appears on the left, centre, or right of the camera image. This is image position only, not measured distance or walking direction.
- **Live text reading:** periodically runs OCR on camera frames and speaks newly detected text.
- **Photo text reader:** select a saved image and extract printed text.
- **Voice output:** Android Text-to-Speech in Hindi or English, subject to installed voice data.
- **Live captions (beta):** on-demand speech-to-text captions with partial results, using the device speech-recognition service.
- **QR/barcode reader:** scans a selected image with on-device ML Kit barcode scanning.
- **Daily medication reminders (beta):** user enters a reminder label and time; Android schedules a repeating daily notification. This is a reminder only, not medical advice or dose guidance.
- **Voice commands:** start/stop assistance, repeat the last description, switch Hindi/English, request help, open Android Settings/Camera/Contacts, open installed launcher apps by spoken name, prepare a phone call in the dialer, and prepare an SMS in the messaging app for user review.
- **No account required:** the app opens directly.

## Build the debug APK

The repository includes a GitHub Actions workflow. Open the Actions tab and select the latest Build Access360 AI APK run. When it succeeds, download the artifact named Access360-AI-debug-apk. The APK is inside that artifact.

You can also build with Android Studio: open this repository as an Android project, install Android SDK Platform 35 and Build Tools 35, use JDK 17 and Gradle 8.9, then run `gradle assembleDebug`.

## Important safety limits

This is an experimental scene-description aid, **not a mobility device**. It does not reliably detect stairs, drop-offs, holes, transparent obstacles, fast-moving traffic, obstacle distance, or whether a route is safe. It must not be used to decide when or where to cross a road or to navigate independently. Continue using a white cane, guide dog, trained mobility techniques, and human assistance where appropriate.

Image labels and OCR can be wrong, delayed, or unavailable in poor lighting. A left/centre/right cue refers only to the camera image, not the user's physical position. Do not rely on this app for emergency, medical, traffic, or other safety-critical decisions. This prototype requires supervised testing with people who have relevant accessibility expertise before any real-world mobility use.

## Privacy and device behaviour

- Camera processing uses on-device ML Kit tasks in this prototype.
- The camera is active only after the user starts assistance and is stopped when the app leaves the foreground.
- Speech commands use the Android speech-recognition service, which may send audio to a service provider depending on device settings.
- Hindi speech output requires a Hindi Text-to-Speech voice installed on the phone.
- Initial ML Kit model downloads may require internet access.

## Project status

Prototype source code is in development. A successful automated build and hands-on device testing are required before calling this release ready.


## Accessibility roadmap

The planned expansion for visual and hearing accessibility—including live captions, optional visual/vibration alerts, QR/document reading, accessible controls, privacy requirements, and safety limits—is tracked in [ACCESSIBILITY_ROADMAP.md](ACCESSIBILITY_ROADMAP.md). Roadmap items are not claimed as implemented until they have been coded and tested on real devices.


## Voice actions (prototype)

The voice-command prototype supports bilingual help, opening matching installed launcher apps by name, opening Android Settings/Camera, and preparing a phone number in the system dialer. It does not place calls automatically. Recognition depends on the Android speech-recognition service and device language support. This is not a full Google Assistant replacement: messaging, payments, emergency calls, arbitrary app workflows, and privileged system actions are not supported.


## Current build scope and limitations

The live captions are on-demand and require the microphone permission plus a compatible Android speech-recognition service; they are not guaranteed to work offline. SMS and calls are prepared in the Android system apps and require the user to review and confirm. QR/barcode scanning currently reads a selected image, not a continuous live camera stream. Automated sound-event classification (doorbell, siren, alarm, etc.), automatic contact-name calling, full WhatsApp control, and arbitrary hands-free control inside every app are not implemented in this build. Medication reminders are basic daily notifications and may be delayed by Android battery policies; they do not verify that a medicine was taken. Do not use the app as a safety monitor or mobility/navigation replacement.
