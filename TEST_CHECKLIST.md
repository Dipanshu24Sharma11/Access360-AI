# Access360 AI — Physical-device test checklist

Record the phone model, Android version, date and result for each test. Do not mark a feature as passed until it has been tested on the actual device.

| Test | Steps | Result |
|---|---|---|
| Install | Install the debug APK from the Actions artifact | Not yet verified |
| Launch | Open app and confirm home screen loads | Not yet verified |
| Camera permission | Deny, then grant camera permission and retry | Not yet verified |
| Live camera | Start assistance; confirm preview appears | Not yet verified |
| Scene labels | Point at stationary objects in good light | Not yet verified |
| Camera OCR | Show a short, large-print page to the camera | Not yet verified |
| Image OCR | Select a clear image containing text | Not yet verified |
| QR scan | Scan a harmless sample QR code | Not yet verified |
| Text-to-Speech | Test English and Hindi if voice data is installed | Not yet verified |
| Speech captions | Grant microphone permission and start captions | Not yet verified |
| Wake phrase | Explicitly start listener, say "Hey Access", then stop it | Not yet verified |
| Contact hand-off | Use a test contact; confirm Android dialler opens | Not yet verified |
| SOS hand-off | Configure a test number; verify dialler opens | Not yet verified |
| Stop camera | Stop assistance and confirm camera preview/analysis stops | Not yet verified |
| Permission denial | Deny optional permissions and check graceful messaging | Not yet verified |

## Acceptance and safety criteria

- The app must explain why a permission is needed before relying on it.
- Camera use must be user-started and visibly active.
- Calls and messages must remain user-confirmed through Android system apps.
- The app must not claim that generic object labels provide reliable obstacle avoidance.
- Do not use the prototype as a mobility/navigation replacement.
- Report failed, flaky or untested features honestly in the hackathon presentation.
