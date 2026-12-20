# Access360 AI — Technical architecture

## Current prototype data flow

```text
Android Activity (Kotlin)
  ├── CameraX preview + ImageAnalysis
  │     ├── ML Kit Object Detection → scene/object labels → TextToSpeech
  │     ├── ML Kit Text Recognition → OCR text → TextToSpeech
  │     └── ML Kit Barcode Scanning → decoded QR/barcode content
  ├── Android SpeechRecognizer
  │     ├── user-started voice command entry
  │     ├── on-demand captions service
  │     └── optional "Hey Access" foreground listener
  ├── Android TextToSpeech → spoken feedback
  ├── Contacts Provider → matching contact → Android dialler
  └── Android intents → SMS/WhatsApp compose hand-off
```

## Current dependencies

- CameraX 1.4.1
- ML Kit Text Recognition 16.0.1
- ML Kit Object Detection 17.0.2
- ML Kit Barcode Scanning 17.3.0
- AndroidX Activity 1.9.3
- AndroidX Lifecycle Runtime 2.8.7
- JDK 17, Gradle 8.9, Android SDK 35

## Planned architecture — not yet implemented

```text
Voice UI
  ├── local wake-word detector (future evaluation)
  └── speech recognition
        └── conversation controller
              ├── local commands + on-device ML
              └── optional Gemini API client (future)
                    └── spoken response
```

Gemini API access is not currently wired into the app. If added, API credentials must not be committed to the repository or embedded as a permanent secret in a distributable APK. A client-side key can be extracted from an APK; a secure backend proxy would be preferable, but hosting and API quotas must be reviewed against the zero-budget requirement.

## Platform constraints

- Android microphone foreground services require user-visible notifications and are subject to version-specific restrictions.
- SpeechRecognizer availability, on-device recognition and language coverage depend on the Android build and installed speech provider.
- Camera use is foreground-only in this prototype.
- ML Kit labels are probabilistic and do not provide depth or safe-route reasoning.
- TTS quality and language availability depend on installed system voice data.

## Build

GitHub Actions workflow: `.github/workflows/android-build.yml`

Build command on a configured Android build runner:

```bash
gradle --no-daemon assembleDebug
```

Output:

```text
app/build/outputs/apk/debug/app-debug.apk
```
