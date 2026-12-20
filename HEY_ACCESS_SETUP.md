# Hey Access setup (Android Default Assistant)

This branch adds an Android VoiceInteractionService + VoiceInteractionSession entry point for Access360 AI.

## What this enables
- Select Access360 AI as the phone's digital assistant (where the OEM exposes third-party assistant selection).
- Invoke the assistant using the phone's supported assistant gesture/button.
- A compact assistant session asks for a Hindi voice command and can open supported installed apps (YouTube, Chrome, Google, Maps, WhatsApp).

## Important limitation
This does **not** implement a guaranteed custom always-on "Hey Access" hotword. Android hotword DSP/HAL access and hotword enrollment are controlled by the device manufacturer and system image. A normal app cannot continuously listen for a wake phrase in the background simply by declaring microphone permission. The existing LiveCaptionService remains a user-started caption service and is not repurposed as a hidden wake-word listener.

## Device setup
1. Install a build made from this branch.
2. Open Android Settings and search for **Digital assistant app** / **Default digital assistant app**.
3. Select **Access360 AI**, if listed.
4. Invoke it using the device's assistant gesture/button.
5. Grant microphone permission when prompted and test the supported commands.

## Verification required
Build with JDK 17, Gradle 8.9, Android SDK 35. Test assistant selection and session invocation on the target Samsung device. OEMs may omit or restrict third-party assistant selection.
