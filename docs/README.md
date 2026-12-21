# Access 360 AI — Free Web Prototype

A browser-based accessibility prototype using HTML, CSS and JavaScript. It does not require a paid API key, account, or backend server.

## Features

- **Camera OCR:** Tesseract.js runs in the browser and attempts English + Hindi text recognition.
- **Voice commands and live captions:** Uses the browser Web Speech API.
- **Speech output:** Uses the browser's built-in SpeechSynthesis API.
- **Quick actions:** Opens the phone dialer with `tel:` and WhatsApp with `wa.me`.

## Run locally

Serve the `docs` folder with a local static web server, or enable GitHub Pages as described below. Camera and microphone access generally require HTTPS or localhost; opening the HTML as a `file://` URL may not work.

## GitHub Pages

1. Open the repository **Settings → Pages**.
2. Under **Build and deployment**, select **Deploy from a branch**.
3. Select branch `feature/access68-standalone` and folder `/docs`, then Save.
4. Wait for the Pages deployment to finish. The site URL is shown in the Pages settings.

## Important limitations

- **₹0 API cost:** This app makes no paid AI/API calls. It still needs internet to load Tesseract.js and its language data from the CDN the first time.
- **Browser support:** Speech recognition is not supported consistently by every browser. Chrome/Edge generally provide the best chance of support, but behavior depends on browser and device.
- **Not an always-on wake word:** “Hey Access” is detected only while the page is open and the user has started listening. Browsers can pause recognition, and this is not an Android background microphone service or a system-wide default assistant.
- **OCR quality:** Results depend on focus, lighting, text size and camera stability. Hindi + English language data may take extra time to download.
- **Call and WhatsApp:** The app only opens the relevant app/link. The user must confirm the call or send the message.
- **Privacy:** Camera and microphone access require browser permission. Video is processed locally by this page; speech recognition behavior may depend on the browser implementation.

This is a prototype, not a certified assistive or emergency system.