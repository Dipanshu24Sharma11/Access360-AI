# Access360 AI — ATLAS Hackathon Submission

**Track:** TC3 — Accessible Everything  
**Project:** Access360 AI  
**Tagline:** See Beyond Vision  
**Team:** Dipanshu Sharma and Anshul Pathania  
**Institution:** PM SHRI GMSSS BEHDALA  
**Platform:** Android  
**Languages:** Hindi and English  
**Prototype status:** Android proof-of-concept; see implementation and limitations below.

## 1. Problem statement

People with visual impairments can face barriers when reading printed text, understanding nearby visual information, identifying QR codes, and using common phone actions. Many tasks require help from another person or several separate applications. Access360 AI explores how a voice-led Android assistant can bring selected accessibility tasks into one interface.

## 2. Proposed solution

Access360 AI is an Android accessibility prototype that combines spoken interaction, camera-based text and scene understanding, and hand-offs to Android's built-in communication tools. The user can start assistance, hear recognized visual information, read text from a selected image, scan QR/barcodes, request live speech captions, and prepare phone actions using voice commands.

The project is designed around large, high-contrast controls and spoken feedback in Hindi or English. It does not copy or repackage Gemini; it is an independent Android application. Gemini integration is a planned extension and is not claimed as implemented in this prototype.

## 3. Implemented prototype capabilities

- Rear-camera preview and on-device ML Kit object/scene labelling while assistance is active.
- Periodic OCR of camera frames and spoken newly detected text.
- OCR for a user-selected image.
- QR/barcode scanning from the camera and selected images.
- Android Text-to-Speech output, subject to installed language voice data.
- On-demand live speech captions using Android speech recognition.
- Voice-command entry for supported app actions and in-app navigation.
- Contact-name lookup after Contacts permission; opens the system dialler so the user confirms the call.
- WhatsApp/SMS hand-off that prepares a message for user review; it does not silently send messages.
- SOS workflow that opens the saved trusted contact in the dialler; it does not place an automatic call.
- Optional wake phrase listener ("Hey Access") using Android SpeechRecognizer. Availability and continuity depend on Android version, speech provider, microphone permissions and battery policies.

## 4. What is innovative

1. **Voice-first access:** combines several common accessibility tasks in one Android prototype.
2. **Local-first visual processing:** ML Kit image labelling and OCR run on-device in the current camera flow.
3. **Hindi and English orientation:** speech input/output can use available device language services.
4. **User-confirmed communication:** call and messaging actions hand off to familiar Android apps for review.
5. **Responsible accessibility design:** explicitly communicates uncertainty and avoids presenting experimental object labels as safe navigation instructions.

## 5. Technology stack

- Kotlin and Android SDK
- CameraX for camera preview and image analysis
- Google ML Kit Text Recognition
- Google ML Kit Object Detection
- Google ML Kit Barcode Scanning
- Android SpeechRecognizer
- Android TextToSpeech
- Android Contacts and dialler intents
- GitHub Actions for automated debug APK builds

## 6. User journey

1. Open Access360 AI and grant only the permissions needed for a selected feature.
2. Start live assistance to activate the camera.
3. Listen to spoken scene labels and detected text.
4. Use voice command or large on-screen controls for supported tasks.
5. Review and confirm any call or message in the Android system application.
6. Stop assistance when finished.

## 7. Safety, privacy and limitations

Access360 AI is an experimental assistive prototype, **not a mobility aid**. Generic object labelling does not reliably detect all obstacles, estimate distance, identify drop-offs or determine a safe path. It must never be used to decide when or where to cross a road or to navigate independently. Users should continue to use a white cane, guide dog, trained mobility techniques and human support where appropriate.

Camera analysis is foreground-only and starts after user action. The current visual pipeline uses on-device ML Kit processing. Android speech recognition may send audio to the selected speech service depending on device settings. The app does not claim that all speech recognition works offline. Calls and messages require user review and confirmation.

The optional wake phrase listener is a prototype built on Android SpeechRecognizer, not a dedicated low-power always-on wake-word engine. It may stop, restart, consume battery or be restricted by device software. It must be started and stopped transparently by the user.

## 8. Future development

- Evaluate a dedicated on-device wake-word engine with transparent foreground controls.
- Add an optional Gemini-powered conversational vision mode after secure API-key handling and quota review.
- Add more robust on-device models for document understanding and scene descriptions.
- Conduct supervised usability testing with people with visual impairments and accessibility specialists.
- Improve multilingual speech reliability and user-configurable speech rate.
- Explore vibration patterns and accessible wearable hardware only after safety evaluation.

## 9. Demonstration and evaluation

Use the included [DEMO_SCRIPT.md](DEMO_SCRIPT.md) and [TEST_CHECKLIST.md](TEST_CHECKLIST.md). Demonstrate text reading, QR scanning, scene labelling and user-confirmed dialler hand-off. Do not stage a real-world obstacle-navigation test or claim that the prototype prevents collisions.

## 10. Build and source

Source code: https://github.com/Dipanshu24Sharma11/Access360-AI

The repository's GitHub Actions workflow builds a debug APK. Open **Actions → Build Access360 AI APK → latest successful run → Artifacts → Access360-AI-debug-apk**. A successful CI build proves compilation, not full device usability; test on a physical Android phone before presenting it as a working feature.

---
**Submission integrity note:** This document distinguishes implemented prototype functions from planned work. Do not describe Gemini live API, guaranteed offline AI, guaranteed continuous wake-word listening, reliable obstacle avoidance, or automatic emergency calling as completed features.
