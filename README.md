# Access360 AI

## Hackathon submission pack

- [Advanced product specification and engineering roadmap](ADVANCED_PRODUCT_SPEC.md)

- [Submission brief](HACKATHON_SUBMISSION.md)
- [3-minute demo script](DEMO_SCRIPT.md)
- [Physical-device test checklist](TEST_CHECKLIST.md)
- [Technical architecture](TECHNICAL_ARCHITECTURE.md)
- [Accessibility roadmap](ACCESSIBILITY_ROADMAP.md)

**Important:** This is an experimental Android prototype. Implemented features and planned work are distinguished in the submission brief. Gemini API integration and reliable mobility-grade obstacle detection are not currently implemented.


**An Android accessibility assistant prototype** for the ATLAS Hackathon — TC3: Accessible Everything.

Team: Dipanshu Sharma and Anshul Pathania  
School: PM SHRI GMSSS BEHDALA  
Languages: Hindi and English  
Platform: Android

## Features in this prototype

- **Live camera scene labels:** uses the rear camera and on-device ML Kit image labelling while assistance is active.
- **Camera scene labels:** describes a likely label in the camera image; this does not estimate distance, direction, or obstacle position.
- **Live text reading:** periodically runs OCR on camera frames and speaks newly detected text.
- **Photo text reader:** select a saved image and extract printed text.
- **Voice output:** Android Text-to-Speech in Hindi or English, subject to installed voice data.
- **Live captions (beta):** on-demand speech-to-text captions with partial results, using the device speech-recognition service.
- **Live QR/barcode scanning (beta):** uses the rear camera stream and ML Kit barcode scanning while the live scanner is enabled; selected-image scanning remains available in code.
- **Daily medication reminders (beta):** user enters a reminder label and time; Android schedules a repeating daily notification. This is a reminder only, not medical advice or dose guidance.
- **Contact-name calling:** searches phone contacts after permission and opens the matching number in the system dialer; user confirms the call.
- **WhatsApp message workflow (beta):** a spoken number and message open a prefilled WhatsApp chat when installed; user reviews and sends. SMS composer fallback is available.
- **SOS workflow:** saves a trusted contact number and opens it in the dialer on an SOS command; no automatic call is placed.
- **Obstacle awareness (experimental):** describes possible objects identified in the camera view. It does not reliably detect all obstacles or measure distance.
- **Voice commands:** start/stop assistance, repeat, captions, live QR scanning, SOS, contact-name calls, WhatsApp message preparation, switch Hindi/English, and open matching installed apps.
- **No account required:** the app opens directly.

## Build the debug APK

The repository includes a GitHub Actions workflow. Open the Actions tab and select the latest Build Access360 AI APK run. When it succeeds, download the artifact named Access360-AI-debug-apk. The APK is inside that artifact.

You can also build with Android Studio: open this repository as an Android project, install Android SDK Platform 35 and Build Tools 35, use JDK 17 and Gradle 8.9, then run `gradle assembleDebug`.

## Important safety limits

This is an experimental scene-description aid, **not a mobility device**. It does not reliably detect stairs, drop-offs, holes, transparent obstacles, fast-moving traffic, obstacle distance, or whether a route is safe. It must not be used to decide when or where to cross a road or to navigate independently. Continue using a white cane, guide dog, trained mobility techniques, and human assistance where appropriate.

Image labels and OCR can be wrong, delayed, or unavailable in poor lighting. Do not rely on this app for emergency, medical, traffic, or other safety-critical decisions. This prototype requires supervised testing with people who have relevant accessibility expertise before any real-world mobility use.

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

Voice commands use Android speech recognition and are not always-listening. The prototype can open matching installed apps, start captions or live QR scanning, search contacts by spoken name and open the selected number in the dialer, prepare a WhatsApp message from a spoken number and text, and open the saved SOS number in the dialer. The user must review and confirm all calls/messages. This is not a full Google Assistant replacement; arbitrary app workflows and privileged system actions are not supported.


## Current build scope and limitations

The live captions are on-demand and require the microphone permission plus a compatible Android speech-recognition service; they are not guaranteed to work offline. SMS and calls are prepared in the Android system apps and require the user to review and confirm. Live QR/barcode scanning, contact-name dialing, a limited WhatsApp message handoff, and SOS dialer workflow have been added to the source but still require automated build and real-device verification. Obstacle awareness is only generic object/scene labelling and is not reliable obstacle detection. Doorbell/siren/alarm classification and full hands-free control inside arbitrary apps are not implemented. Captions remain on-demand and depend on Android speech recognition. Medication reminders are basic daily notifications and may be delayed by Android battery policies; they do not verify that a medicine was taken. Do not use the app as a safety monitor or mobility/navigation replacement.


## Latest accessibility updates

- Voice commands now support in-app scrolling: scroll up/down and jump to the top/bottom. Commands are started by the user; this is not a wake-word always-listening assistant or full system-wide Samsung Voice Assistant replacement.
- Live captions run in a user-started Android microphone foreground service with a persistent notification. The user can stop captions from the notification or app. The device speech-recognition provider may require internet, may not support Hindi/English equally, and Android battery/privacy policies can interrupt service operation. Audio is transcribed in memory; the app does not save audio recordings.
- Camera awareness uses ML Kit object detection and reports a detected object's approximate left/centre/right position within the camera image. This is not depth sensing, distance estimation, guaranteed obstacle detection, or safe-route guidance. It may miss objects or misclassify them.
- Contact-name lookup continues to require Contacts permission and opens the system dialler for user confirmation.
- Background camera operation is not enabled. Camera-based guidance stops when the app leaves the foreground.


## UI, voice and camera-monitoring refresh

- The main screen now uses larger, high-contrast controls, clear sections, larger live captions and a dedicated rear-camera preview area.
- The primary "Start live assistance" action starts the rear camera and runs the available on-device object detector automatically; there is no separate obstacle-awareness button.
- After the user has explicitly started monitoring once, the app remembers that opt-in and attempts to resume monitoring when the app returns to the foreground. Android pauses camera use while the app is backgrounded; it does not secretly keep the camera running.
- Voice output attempts to select an installed male TTS voice for the selected language when the Android speech engine exposes one. If no male voice is available, the phone's default voice is used. ChatGPT's proprietary voice is not bundled.
- This remains an early assistive prototype. ML Kit's general object detector is not a dedicated pedestrian obstacle/depth model; it can miss hazards and cannot measure distance, detect all floor-level obstacles, or certify a safe route. Do not use it as a replacement for a white cane, guide dog or mobility support.
