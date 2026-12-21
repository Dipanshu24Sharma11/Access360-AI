(() => {
  "use strict";

  const CONFIG = { wakeWord: "hey access", speechLang: "hi-IN", ocrLang: "eng+hin" };
  const $ = (id) => document.getElementById(id);
  const video = $("video");
  const canvas = $("canvas");
  const caption = $("liveCaption");
  const summary = $("camSummary");
  const progress = $("ocrProgress");
  const status = $("statusBadge");
  const phoneInput = $("phoneNumber");
  const messageInput = $("messageText");
  let recognition = null;
  let listening = false;
  let awake = false;
  let cameraStream = null;
  let readingOCR = false;

  function log(message) {
    const line = document.createElement("p");
    line.textContent = "[" + new Date().toLocaleTimeString() + "] " + message;
    $("logBox").appendChild(line);
    $("logBox").scrollTop = $("logBox").scrollHeight;
  }
  function setStatus(text, kind = "") {
    status.textContent = text;
    status.className = "badge" + (kind ? " " + kind : "");
  }
  function showCaption(text) { caption.textContent = text; }
  function speak(text) {
    showCaption("Access 360: " + text);
    log("Assistant: " + text);
    if ("speechSynthesis" in window) {
      window.speechSynthesis.cancel();
      const utterance = new SpeechSynthesisUtterance(text);
      utterance.lang = CONFIG.speechLang;
      window.speechSynthesis.speak(utterance);
    }
  }
  function getPhoneNumber() {
    const value = phoneInput.value.replace(/[^0-9]/g, "");
    if (value.length < 8 || value.length > 15) {
      speak("कृपया पहले सही फोन नंबर country code के साथ भरें।");
      phoneInput.focus();
      return null;
    }
    return value;
  }
  async function startCamera() {
    if (!navigator.mediaDevices?.getUserMedia) {
      progress.textContent = "Camera is unavailable. Use HTTPS in a supported browser.";
      log("Camera API unavailable; HTTPS is required.");
      return false;
    }
    try {
      if (!cameraStream) {
        cameraStream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: { ideal: "environment" } }, audio: false });
        video.srcObject = cameraStream;
      }
      await video.play();
      progress.textContent = "Camera ready. Place text in view and press Read text.";
      log("Camera started.");
      return true;
    } catch (error) {
      progress.textContent = "Camera permission or device error: " + error.message;
      log("Camera error: " + error.message);
      return false;
    }
  }
  async function readCameraOCR() {
    if (readingOCR) return;
    if (!window.Tesseract) {
      speak("OCR library load नहीं हुई। इंटरनेट कनेक्शन जाँचें और पेज reload करें।");
      return;
    }
    if (!cameraStream && !(await startCamera())) return;
    if (!video.videoWidth || !video.videoHeight) {
      speak("कैमरा तैयार हो रहा है। कृपया फिर से कोशिश करें।");
      return;
    }
    readingOCR = true;
    $("readCamBtn").disabled = true;
    setStatus("Reading text", "active");
    progress.textContent = "Preparing OCR language data…";
    try {
      canvas.width = video.videoWidth;
      canvas.height = video.videoHeight;
      const context = canvas.getContext("2d", { willReadFrequently: true });
      context.drawImage(video, 0, 0, canvas.width, canvas.height);
      const result = await Tesseract.recognize(canvas, CONFIG.ocrLang, {
        logger: (event) => {
          if (event.status === "recognizing text") {
            progress.textContent = "Reading text: " + Math.round(event.progress * 100) + "%";
          } else if (event.status) {
            progress.textContent = event.status;
          }
        }
      });
      const text = (result.data.text || "").replace(/[ \t]+/g, " ").trim();
      if (text) {
        summary.textContent = text;
        const spoken = text.length > 350 ? text.slice(0, 350) + "…" : text;
        speak("कैमरा में यह टेक्स्ट मिला: " + spoken);
        log("OCR completed.");
      } else {
        summary.textContent = "No clear text found. Try better lighting and hold the camera steady.";
        speak("कोई साफ टेक्स्ट नहीं मिला। रोशनी बेहतर करके फिर कोशिश करें।");
      }
      progress.textContent = "OCR finished. Language: English + Hindi.";
    } catch (error) {
      progress.textContent = "OCR error: " + error.message;
      log("OCR error: " + error.message);
      speak("टेक्स्ट पढ़ने में समस्या आई।");
    } finally {
      readingOCR = false;
      $("readCamBtn").disabled = false;
      setStatus(listening ? (awake ? "Awake & listening" : "Listening") : "Ready", listening ? "active" : "");
    }
  }
  function triggerCall() {
    const number = getPhoneNumber();
    if (!number) return;
    log("Opening phone app for " + number + ".");
    window.location.href = "tel:+" + number;
  }
  function triggerWhatsApp() {
    const number = getPhoneNumber();
    if (!number) return;
    const url = "https://wa.me/" + number + "?text=" + encodeURIComponent(messageInput.value);
    log("Opening WhatsApp chat for " + number + ".");
    window.open(url, "_blank", "noopener,noreferrer");
  }
  function handleCommand(transcript) {
    const clean = transcript.toLocaleLowerCase("en-IN").trim();
    showCaption("Heard: " + transcript);
    log("Heard: " + transcript);
    if (clean.includes(CONFIG.wakeWord) || clean.includes("hey excess")) {
      awake = true;
      setStatus("Awake & listening", "active");
      speak("हाँ जी, बताइए क्या काम करना है?");
      return;
    }
    if (!awake) return;
    if (/(camera|कैमरा|लिखा|read|पढ़ो|padho)/i.test(clean)) {
      readCameraOCR();
    } else if (/(call|कॉल|फोन|फ़ोन)/i.test(clean)) {
      triggerCall();
    } else if (/(whatsapp|व्हाट्सएप|message|मैसेज)/i.test(clean)) {
      triggerWhatsApp();
    } else {
      speak("आप कह सकते हैं: कैमरा पढ़ो, कॉल करो, या WhatsApp खोलो।");
    }
  }
  function setupRecognition() {
    const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRecognition) {
      speak("इस ब्राउज़र में speech recognition उपलब्ध नहीं है। Chrome या Edge में HTTPS के साथ कोशिश करें।");
      return null;
    }
    const rec = new SpeechRecognition();
    rec.lang = CONFIG.speechLang;
    rec.continuous = true;
    rec.interimResults = true;
    rec.onresult = (event) => {
      let interim = "";
      for (let i = event.resultIndex; i < event.results.length; i++) {
        const phrase = event.results[i][0].transcript;
        if (event.results[i].isFinal) handleCommand(phrase);
        else interim += phrase;
      }
      if (interim) showCaption("Live caption: " + interim);
    };
    rec.onerror = (event) => {
      log("Speech recognition error: " + event.error);
      if (event.error === "not-allowed" || event.error === "service-not-allowed") {
        listening = false;
        setStatus("Microphone blocked", "error");
      }
    };
    rec.onend = () => {
      if (listening) {
        try { rec.start(); } catch (error) { log("Could not restart speech recognition: " + error.message); }
      }
    };
    return rec;
  }

  $("startBtn").addEventListener("click", async () => {
    await startCamera();
    if (!recognition) recognition = setupRecognition();
    if (!recognition) return;
    try {
      listening = true;
      recognition.start();
      setStatus("Listening", "active");
      log("Voice recognition and live captions started.");
    } catch (error) {
      if (error.name !== "InvalidStateError") {
        listening = false;
        setStatus("Could not start", "error");
        log("Speech start error: " + error.message);
      }
    }
  });
  $("stopBtn").addEventListener("click", () => {
    listening = false;
    awake = false;
    if (recognition) recognition.stop();
    setStatus("Stopped");
    showCaption("Listening stopped.");
    log("Listening stopped.");
  });
  $("camBtn").addEventListener("click", startCamera);
  $("readCamBtn").addEventListener("click", readCameraOCR);
  $("callBtn").addEventListener("click", triggerCall);
  $("waBtn").addEventListener("click", triggerWhatsApp);
  window.addEventListener("pagehide", () => {
    listening = false;
    if (recognition) recognition.stop();
    if (cameraStream) cameraStream.getTracks().forEach((track) => track.stop());
  });
  log("Access 360 AI ready. Browser permissions may be required.");
})();