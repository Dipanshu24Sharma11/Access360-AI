# Access360 AI — Hackathon build

## Included accessibility features
- Live camera assistance with on-device object detection and text recognition.
- Read text from a selected image (OCR).
- QR/barcode scanning.
- On-demand screen reading through Android Accessibility Service.
- Hindi/English UI and voice-command support.
- Live captions using Android speech recognition, with a persistent stop notification.
- Emergency contact flow and medication reminders.
- Android default-assistant entry point (device/OEM dependent).
- Experimental Hey Access wake-phrase listener.

## Hey Access demo
1. Install the debug APK and open Access360 AI.
2. Grant microphone permission.
3. Tap **Start Hey Access**. Android requires the microphone foreground service to be started while the app is visible.
4. Keep the display on and say **Hey Access**.
5. The prototype opens Access360's command screen and asks for the next command.
6. Stop the listener from its persistent notification.

## Important platform limits
The wake phrase implementation uses Android's SpeechRecognizer in a user-started microphone foreground service. It is an experimental screen-on wake listener, not a low-power DSP/hardware hotword engine like Google Assistant. Recognition availability, language packs, battery behavior, and OEM background restrictions vary by device. It stops when the screen turns off. It does not guarantee wake-word detection while the app is force-stopped, after reboot, or with the display off.

The command prompt currently routes through the app's command UI; this is not a fully invisible assistant overlay. The Android VoiceInteractionService registration is a separate assistant entry point and may only appear in device settings if the OEM supports third-party assistants.

## Safety and privacy
- Microphone listening is user-initiated and indicated by an ongoing notification.
- Stop listening from the notification at any time.
- Captions and wake phrase processing use Android speech recognition services; behavior may vary with offline language pack availability and system provider.
- Camera descriptions are assistive hints, not a guarantee that a route is safe. Continue using a white cane, guide dog, or trained mobility support.

## Build and verification
GitHub Actions builds a debug APK. A green workflow result confirms compilation only; install and test on the target Samsung phone before presenting it as fully working.
