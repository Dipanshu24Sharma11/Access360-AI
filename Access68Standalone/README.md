# Access68 Android starter

A standalone Android Studio project for the Access68 prototype. It is separate from the existing Access360 AI app so its package name and build configuration do not overwrite the current application.

## Included
- Kotlin + Jetpack Compose starter UI
- OpenRouter chat client with selectable model IDs
- Android 10+ baseline (minSdk 29)

## Build
Open **Access68Standalone** in Android Studio, sync Gradle, then run the app or use **Build > Build APK(s)**.

## Important limitations
- OpenRouter free model availability, quotas, and rate limits can change. A free model ID does not guarantee uninterrupted free access.
- Background wake-word detection and floating live captions are not implemented in this starter yet; Android background microphone restrictions also apply.
- Never commit a real API key. Enter it locally in the app; this starter does not persist it.
- This is source code, not a tested APK. Run a Gradle build and device tests before presenting it as working.
