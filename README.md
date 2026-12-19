# Access360 AI

**AI-powered accessibility assistant** for the ATLAS Hackathon (TC3 – Accessible Everything).

Team:
- Dipanshu Sharma
- Anshul Pathania
- PM SHRI GMSSS BEHDALA

## What this prototype includes
- **Smart Text Scanner:** choose or capture an image and extract text on-device with Google ML Kit Text Recognition.
- **Voice Reader:** read extracted or typed text aloud with Android Text-to-Speech.
- **Object Labels:** identify common image labels on-device with ML Kit Image Labeling.
- **Speech Captions:** use Android SpeechRecognizer to turn speech into text.
- **Hindi / English interface:** switch the main interface language.

## Build
Open this repository in Android Studio (or GitHub Codespaces with an Android build environment), allow Gradle sync, then build the debug APK:
```bash
gradle assembleDebug
```
The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Requirements and limitations
- Android 6.0 (API 23) or newer.
- OCR and image labeling use on-device ML Kit models; the first model download may require internet.
- Speech recognition is provided by the Android device's speech service and may require internet or an installed speech service.
- Hindi Text-to-Speech depends on Hindi voice data being installed on the device.
- Object labels can be incorrect. Do not rely on them for navigation, road safety, medicine, emergencies, or other safety-critical decisions.
- This is a hackathon prototype, not a certified assistive or medical device.

## Privacy
The app does not require an account or ask for a login. Images are processed locally by the app's ML Kit tasks; speech recognition is handled by the device's configured Android speech service. Review that service's privacy terms before use.
