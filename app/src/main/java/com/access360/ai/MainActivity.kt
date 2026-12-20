package com.access360.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.database.Cursor
import android.provider.ContactsContract
import android.app.AlertDialog
import android.widget.EditText
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Access360 AI is an assistive scene-description prototype.
 * It is NOT a mobility aid and must never be used as a replacement for a white cane,
 * guide dog, human assistance, or established mobility training.
 */
class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var isAssistanceRunning = false
    private var isHindi = false
    private var lastSpokenLabel = ""
    private var lastSpokenAt = 0L
    private var lastOcrAt = 0L
    private var lastOcrText = ""
    private var latestDescription = ""
    private var speechRecognizer: SpeechRecognizer? = null
    private var isCaptionsRunning = false
    private var pendingCaptionsStart = false
    private var pendingContactName = ""
    private var qrScannerEnabled = false
    private var lastScannedCode = ""
    private val captionHandler = Handler(Looper.getMainLooper())
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val processingFrame = AtomicBoolean(false)
    private lateinit var previewView: PreviewView
    private lateinit var mainScrollView: ScrollView
    private lateinit var statusView: TextView
    private lateinit var descriptionView: TextView
    private lateinit var startButton: Button
    private lateinit var languageButton: Button
    private lateinit var captionsButton: Button
    private lateinit var captionsView: TextView

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted && android.os.Build.VERSION.SDK_INT >= 33) {
            showMessage(if (isHindi) "नोटिफिकेशन अनुमति बंद है; रिमाइंडर सूचना नहीं दिख पाएगी।" else "Notifications are disabled; reminder alerts may not appear.")
        }
    }

    private val contactsPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) performContactCall(pendingContactName)
        else speak(if (isHindi) "कॉन्टैक्ट अनुमति नहीं मिली।" else "Contacts permission was denied.")
    }

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startLiveCamera()
        else speak(if (isHindi) "कैमरा अनुमति नहीं मिली। लाइव सहायता शुरू नहीं हो सकती।" else "Camera permission was denied. Live assistance cannot start.")
    }

    private val microphonePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingCaptionsStart) {
                pendingCaptionsStart = false
                startLiveCaptions()
            } else launchVoiceCommand()
        } else {
            pendingCaptionsStart = false
            showMessage(if (isHindi) "माइक्रोफोन अनुमति नहीं मिली।" else "Microphone permission was denied.")
        }
    }

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val image = InputImage.fromFilePath(this, uri)
                statusView.text = if (isHindi) "चित्र का टेक्स्ट पढ़ रहे हैं…" else "Reading image text…"
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
                    .addOnSuccessListener { result ->
                        val text = result.text
                        descriptionView.text = if (text.isBlank())
                            (if (isHindi) "कोई टेक्स्ट नहीं मिला।" else "No text found.")
                        else text
                        latestDescription = text
                        if (text.isNotBlank()) speak(text)
                        statusView.text = if (isHindi) "टेक्स्ट स्कैन पूरा हुआ" else "Text scan complete"
                    }
                    .addOnFailureListener { showMessage(if (isHindi) "टेक्स्ट नहीं पढ़ पाए।" else "Could not read the text.") }
            } catch (_: Exception) {
                showMessage(if (isHindi) "चित्र नहीं खुल पाया।" else "Could not open image.")
            }
        }
    }


    private val qrPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val image = InputImage.fromFilePath(this, uri)
                BarcodeScanning.getClient().process(image)
                    .addOnSuccessListener { codes ->
                        val value = codes.firstOrNull()?.rawValue
                        val message = if (value.isNullOrBlank())
                            (if (isHindi) "कोई QR या बारकोड नहीं मिला।" else "No QR or barcode found.")
                        else (if (isHindi) "कोड में यह जानकारी है: " else "Code contains: ") + value
                        latestDescription = message
                        descriptionView.text = message
                        speak(message)
                    }
                    .addOnFailureListener { speak(if (isHindi) "कोड पढ़ा नहीं जा सका।" else "Could not read the code.") }
            } catch (_: Exception) {
                speak(if (isHindi) "चित्र नहीं खुल पाया।" else "Could not open image.")
            }
        }
    }

    private val voiceCommand = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (spoken != null) handleVoiceCommand(spoken.lowercase(Locale.ROOT))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tts = TextToSpeech(this, this)
        buildScreen()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this)
        mainScrollView = scroll
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 22, 20, 24)
            setBackgroundColor(0xFFF3F6FB.toInt())
        }
        val title = TextView(this).apply {
            text = "Access360 AI"
            textSize = 29f
            gravity = Gravity.CENTER
            setTextColor(0xFF123A70.toInt())
            contentDescription = "Access360 AI accessibility assistant"
        }
        val subtitle = TextView(this).apply {
            text = if (isHindi) "लाइव दृश्य और आवाज़ सहायक" else "Live scene and voice assistant"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(0xFF40536B.toInt())
        }
        previewView = PreviewView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 280
            )
            contentDescription = if (isHindi) "लाइव कैमरा दृश्य" else "Live camera preview"
        }
        statusView = TextView(this).apply {
            textSize = 16f
            setTextColor(0xFF174A83.toInt())
            text = if (isHindi) "कैमरा बंद है" else "Camera is off"
            setPadding(4, 12, 4, 8)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        descriptionView = TextView(this).apply {
            textSize = 18f
            setTextColor(0xFF17283D.toInt())
            setPadding(16, 18, 16, 18)
            setBackgroundColor(0xFFFFFFFF.toInt())
            text = welcomeText()
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        startButton = button(if (isHindi) "सहायता शुरू करें" else "Start assistance") {
            if (isAssistanceRunning) stopLiveCamera() else requestCameraAndStart()
        }
        val readButton = button(if (isHindi) "चित्र से टेक्स्ट पढ़ें" else "Read text from an image") {
            imagePicker.launch("image/*")
        }
        val repeatButton = button(if (isHindi) "आखिरी निर्देश दोहराएँ" else "Repeat last description") {
            if (latestDescription.isNotBlank()) speak(latestDescription)
            else speak(if (isHindi) "अभी कोई विवरण उपलब्ध नहीं है।" else "No description is available yet.")
        }
        val commandButton = button(if (isHindi) "आवाज़ से कमांड दें" else "Give a voice command") {
            listenForCommand()
        }
        languageButton = button("हिंदी / English") {
            isHindi = !isHindi
            refreshLanguage()
        }
        captionsView = TextView(this).apply {
            textSize = 22f
            setTextColor(0xFF101820.toInt())
            setPadding(16, 18, 16, 18)
            setBackgroundColor(0xFFFFFFFF.toInt())
            text = if (isHindi) "लाइव कैप्शन यहाँ दिखेंगे" else "Live captions will appear here"
            contentDescription = if (isHindi) "लाइव कैप्शन" else "Live captions"
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        captionsButton = button(if (isHindi) "लाइव कैप्शन शुरू करें" else "Start live captions") {
            if (isCaptionsRunning) stopLiveCaptions() else startLiveCaptions()
        }
        val qrButton = button(if (isHindi) "लाइव QR / बारकोड स्कैन टॉगल करें" else "Toggle live QR / barcode scan") {
            qrScannerEnabled = !qrScannerEnabled
            if (qrScannerEnabled) { lastScannedCode = ""; requestCameraAndStart() }
            speak(if (isHindi) (if (qrScannerEnabled) "लाइव QR स्कैन चालू है।" else "लाइव QR स्कैन बंद है।")
                else (if (qrScannerEnabled) "Live QR scan is on." else "Live QR scan is off."))
        }
        val sosButton = button(if (isHindi) "SOS / इमरजेंसी कॉल" else "SOS / Emergency call") { startSos() }
        val obstacleButton = button(if (isHindi) "ऑब्स्टेकल अवेयरनेस शुरू करें" else "Start obstacle awareness") {
            requestCameraAndStart()
            speak(if (isHindi) "कैमरा दृश्य में संभावित वस्तुओं का वर्णन करेगा। यह दूरी या सुरक्षित रास्ता नहीं बता सकता। सफेद छड़ी का उपयोग जारी रखें।"
                else "The camera describes possible objects in view. It cannot measure distance or confirm a safe path. Keep using your white cane.")
        }
        val medicationButton = button(if (isHindi) "दवा का रिमाइंडर सेट करें" else "Set medication reminder") {
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            showMedicationReminderDialog()
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(previewView)
        root.addView(statusView)
        root.addView(startButton)
        root.addView(readButton)
        root.addView(repeatButton)
        root.addView(commandButton)
        root.addView(languageButton)
        root.addView(captionsButton)
        root.addView(captionsView)
        root.addView(qrButton)
        root.addView(obstacleButton)
        root.addView(sosButton)
        root.addView(medicationButton)
        root.addView(descriptionView)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun showMedicationReminderDialog() {
        val input = EditText(this).apply {
            hint = if (isHindi) "दवा का नाम" else "Medication name"
            contentDescription = hint
        }
        AlertDialog.Builder(this)
            .setTitle(if (isHindi) "दवा का रिमाइंडर" else "Medication reminder")
            .setMessage(if (isHindi) "दवा का नाम लिखें। ऐप दवा या खुराक prescribe नहीं करता।" else "Enter the medication name. The app does not prescribe medicines or doses.")
            .setView(input)
            .setNegativeButton(if (isHindi) "रद्द करें" else "Cancel", null)
            .setPositiveButton(if (isHindi) "समय चुनें" else "Choose time") { _, _ ->
                val medicine = input.text.toString().trim()
                if (medicine.isBlank()) {
                    speak(if (isHindi) "पहले दवा का नाम लिखें।" else "Enter a medication name first.")
                } else {
                    val now = java.util.Calendar.getInstance()
                    TimePickerDialog(this, { _, hour, minute ->
                        scheduleMedicationReminder(medicine, hour, minute)
                    }, now.get(java.util.Calendar.HOUR_OF_DAY), now.get(java.util.Calendar.MINUTE), false).show()
                }
            }.show()
    }

    private fun scheduleMedicationReminder(name: String, hour: Int, minute: Int) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = (name + hour + minute).hashCode()
        val intent = Intent(this, MedicationReminderReceiver::class.java).apply {
            putExtra(MedicationReminderReceiver.EXTRA_MEDICATION_NAME, name)
        }
        val pending = PendingIntent.getBroadcast(this, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val first = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(java.util.Calendar.DAY_OF_YEAR, 1)
        }
        alarmManager.setInexactRepeating(AlarmManager.RTC_WAKEUP, first.timeInMillis, AlarmManager.INTERVAL_DAY, pending)
        val time = String.format(java.util.Locale.getDefault(), "%02d:%02d", hour, minute)
        speak(if (isHindi) "$name के लिए रोज़ $time बजे रिमाइंडर सेट किया गया।" else "A daily reminder for $name is set at $time.")
    }

    private fun button(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 16f
            setOnClickListener { action() }
        }

    private fun welcomeText() = if (isHindi)
        "सुरक्षित उपयोग: यह ऐप केवल दृश्य का सामान्य वर्णन करता है। रास्ता सुरक्षित है या नहीं, यह नहीं बता सकता। चलने के लिए अपनी सफेद छड़ी या प्रशिक्षित सहायता का उपयोग जारी रखें।"
    else
        "Safety first: This app gives general scene descriptions only. It cannot confirm that a path is safe. Keep using your white cane, guide dog or trained mobility support."

    private fun refreshLanguage() {
        startButton.text = if (isAssistanceRunning) {
            if (isHindi) "सहायता बंद करें" else "Stop assistance"
        } else {
            if (isHindi) "सहायता शुरू करें" else "Start assistance"
        }
        descriptionView.text = welcomeText()
        statusView.text = if (isAssistanceRunning)
            (if (isHindi) "लाइव कैमरा चालू है" else "Live camera is on")
        else (if (isHindi) "कैमरा बंद है" else "Camera is off")
    }

    private fun requestCameraAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startLiveCamera()
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startLiveCamera() {
        if (isAssistanceRunning) return
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                cameraProvider = future.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(cameraExecutor) { proxy -> analyzeFrame(proxy) }
                cameraProvider?.unbindAll()
                cameraProvider?.bindToLifecycle(
                    this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
                )
                isAssistanceRunning = true
                startButton.text = if (isHindi) "सहायता बंद करें" else "Stop assistance"
                statusView.text = if (isHindi) "लाइव कैमरा चालू है" else "Live camera is on"
                speak(if (isHindi)
                    "लाइव दृश्य विवरण शुरू है। याद रखें, यह सुरक्षित रास्ते की गारंटी नहीं देता। अपनी सफेद छड़ी का उपयोग जारी रखें।"
                else
                    "Live scene descriptions are on. This does not guarantee a safe path. Continue using your white cane.")
            } catch (_: Exception) {
                isAssistanceRunning = false
                showMessage(if (isHindi) "कैमरा शुरू नहीं हो पाया।" else "Could not start the camera.")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun analyzeFrame(proxy: ImageProxy) {
        val mediaImage = proxy.image
        if (mediaImage == null || !processingFrame.compareAndSet(false, true)) {
            proxy.close()
            return
        }

        val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
        val detectorOptions = ObjectDetectorOptions.Builder().setDetectorMode(ObjectDetectorOptions.STREAM_MODE).enableClassification().build()
        val detector = ObjectDetection.getClient(detectorOptions)
        val now = SystemClock.elapsedRealtime()
        val shouldReadText = now - lastOcrAt >= 2800L
        if (shouldReadText) lastOcrAt = now
        val shouldScanQr = qrScannerEnabled
        val pendingTasks = AtomicInteger(1 + (if (shouldReadText) 1 else 0) + (if (shouldScanQr) 1 else 0))
        var recognizer: com.google.mlkit.vision.text.TextRecognizer? = null
        fun finishFrame() {
            if (pendingTasks.decrementAndGet() == 0) {
                detector.close()
                recognizer?.close()
                proxy.close()
                processingFrame.set(false)
            }
        }
        detector.process(input).addOnSuccessListener { objects ->
            val item = objects.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
            if (item != null) {
                val label = item.labels.maxByOrNull { it.confidence }?.let { if (it.confidence >= 0.55f) it.text else null } ?: if (isHindi) "वस्तु" else "object"
                val x = item.boundingBox.centerX()
                val zone = if (x < proxy.width / 3f) { if (isHindi) "बाईं ओर" else "left side" } else if (x > proxy.width * 2f / 3f) { if (isHindi) "दाईं ओर" else "right side" } else { if (isHindi) "बीच में" else "centre" }
                val key = label + "_" + zone
                val nowMs = System.currentTimeMillis()
                if (key != lastSpokenLabel || nowMs - lastSpokenAt > 6500L) {
                    lastSpokenLabel = key
                    lastSpokenAt = nowMs
                    val description = if (isHindi) "कैमरे की छवि में ${zone} एक ${label} दिख रही है। इसकी दूरी या रास्ते की सुरक्षा पता नहीं है।" else "A ${label} appears on the ${zone} of the camera image. Its distance and path safety are unknown."
                    runOnUiThread { latestDescription = description; descriptionView.text = description; if (isAssistanceRunning) speak(description) }
                }
            }
        }.addOnCompleteListener { finishFrame() }

        if (shouldScanQr) {
            val scanner = BarcodeScanning.getClient()
            scanner.process(input).addOnSuccessListener { codes ->
                val value = codes.firstOrNull()?.rawValue
                if (!value.isNullOrBlank() && value != lastScannedCode) {
                    lastScannedCode = value
                    val message = (if (isHindi) "लाइव QR या बारकोड मिला: " else "Live QR or barcode detected: ") + value
                    runOnUiThread { latestDescription = message; descriptionView.text = message; speak(message) }
                }
            }.addOnCompleteListener { scanner.close(); finishFrame() }
        }

        if (shouldReadText) {
            recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer!!.process(input)
                .addOnSuccessListener { result ->
                    val recognized = result.text.trim().replace(Regex("\\s+"), " ")
                    if (recognized.length >= 3 && recognized != lastOcrText) {
                        lastOcrText = recognized
                        val shortText = recognized.take(110)
                        val spoken = if (isHindi)
                            "कैमरे में लिखा टेक्स्ट: ${shortText}"
                        else
                            "Text seen by the camera: ${shortText}"
                        runOnUiThread {
                            latestDescription = spoken
                            descriptionView.text = spoken
                            if (isAssistanceRunning) speak(spoken)
                        }
                    }
                }
                .addOnCompleteListener { finishFrame() }
        }
    }

    private fun stopLiveCamera() {
        cameraProvider?.unbindAll()
        isAssistanceRunning = false
        startButton.text = if (isHindi) "सहायता शुरू करें" else "Start assistance"
        statusView.text = if (isHindi) "कैमरा बंद है" else "Camera is off"
        speak(if (isHindi) "लाइव सहायता बंद है।" else "Live assistance is off.")
    }

    private fun speak(text: String) {
        val locale = if (isHindi) Locale("hi", "IN") else Locale.US
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            showMessage(if (isHindi) "इस भाषा की आवाज़ इंस्टॉल नहीं है।" else "The selected voice is not installed.")
            return
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "access360-guidance")
    }

    private fun listenForCommand() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        launchVoiceCommand()
    }

    private fun launchVoiceCommand() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isHindi) "hi-IN" else "en-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (isHindi) "कमांड बोलें" else "Say a command")
        }
        try {
            voiceCommand.launch(intent)
        } catch (_: Exception) {
            showMessage(if (isHindi) "आवाज़ पहचान सेवा उपलब्ध नहीं है।" else "Speech recognition service is unavailable.")
        }
    }

    private fun startLiveCaptions() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak(if (isHindi) "इस फोन पर स्पीच रिकग्निशन उपलब्ध नहीं है।" else "Speech recognition is unavailable on this phone.")
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingCaptionsStart = true
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        isCaptionsRunning = true
        captionsButton.text = if (isHindi) "लाइव कैप्शन बंद करें" else "Stop live captions"
        speechRecognizer = (if (android.os.Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        } else {
            SpeechRecognizer.createSpeechRecognizer(this)
        }).also { recognizer ->
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    statusView.text = if (isHindi) "कैप्शन सुन रहे हैं…" else "Listening for captions…"
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) { restartCaptionRecognition() }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!text.isNullOrBlank()) runOnUiThread { captionsView.text = text }
                    restartCaptionRecognition()
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!text.isNullOrBlank()) runOnUiThread { captionsView.text = text }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        listenForCaptionChunk()
    }

    private fun listenForCaptionChunk() {
        if (!isCaptionsRunning) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isHindi) "hi-IN" else "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            stopLiveCaptions()
        }
    }

    private fun restartCaptionRecognition() {
        if (isCaptionsRunning) captionHandler.postDelayed({ listenForCaptionChunk() }, 350L)
    }

    private fun stopLiveCaptions() {
        isCaptionsRunning = false
        captionHandler.removeCallbacksAndMessages(null)
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        captionsButton.text = if (isHindi) "लाइव कैप्शन शुरू करें" else "Start live captions"
        statusView.text = if (isHindi) "कैप्शन बंद हैं" else "Captions are off"
    }

    private fun handleVoiceCommand(command: String) {
        val normalized = command.lowercase(Locale.ROOT).trim().map { ch ->
            when (ch) {
                '०' -> '0'; '१' -> '1'; '२' -> '2'; '३' -> '3'; '४' -> '4'
                '५' -> '5'; '६' -> '6'; '७' -> '7'; '८' -> '8'; '९' -> '9'
                else -> ch
            }
        }.joinToString("")
        val numberMatch = Regex("[+]?[0-9][0-9\\s-]{5,}").find(normalized)
        when {
            normalized.contains("help") || normalized.contains("मदद") || normalized.contains("क्या कर") -> {
                speak(if (isHindi)
                    "आप कह सकते हैं: सहायता शुरू करो, कैप्शन शुरू करो, QR स्कैन करो, SOS, किसी कॉन्टैक्ट को कॉल करो, व्हाट्सएप नंबर और मैसेज बोलो, आखिरी जानकारी दोहराओ, हिंदी या अंग्रेज़ी चुनो, या ऐप का नाम बोलकर खोलो।"
                else
                    "You can say: start assistance, start captions, scan QR, SOS, call a contact by name, WhatsApp followed by a number and message, repeat, switch language, or open an app by name.")
            }
            (normalized.contains("sos") || normalized.contains("emergency") || normalized.contains("इमरजेंसी") || normalized.contains("आपातकाल")) -> startSos()
            (normalized.contains("whatsapp") || normalized.contains("व्हाट्सएप")) && numberMatch != null -> {
                val rawNumber = numberMatch.value.replace(Regex("[\\s-]"), "").removePrefix("+")
                val number = if (rawNumber.length == 10) "91" + rawNumber else rawNumber
                val body = normalized.substringAfter("message", "").ifBlank { normalized.substringAfter("मैसेज", "").ifBlank { normalized.substringAfter("संदेश", "") } }.trim()
                if (body.isBlank()) speak(if (isHindi) "मैसेज के शब्द भी बोलें।" else "Also say the message text.")
                else try {
                    val wa = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/" + number + "?text=" + android.net.Uri.encode(body))).setPackage("com.whatsapp")
                    startActivity(wa)
                    speak(if (isHindi) "व्हाट्सएप संदेश खुल गया है। भेजने से पहले जाँचें।" else "WhatsApp message opened. Review it before sending.")
                } catch (_: Exception) {
                    val sms = Intent(Intent.ACTION_SENDTO).apply { data = android.net.Uri.parse("smsto:" + number); putExtra("sms_body", body) }
                    try { startActivity(sms) } catch (_: Exception) { speak("No messaging app found.") }
                }
            }
            (normalized.contains("call") || normalized.contains("फोन") || normalized.contains("कॉल")) && numberMatch == null -> {
                val contact = normalized.replace("call", "").replace("फोन करो", "").replace("कॉल करो", "").replace("को कॉल", "").replace("को फोन", "").replace("कॉल", "").replace("फोन", "").trim().removeSuffix(" को").trim()
                if (contact.isNotBlank()) callContactByName(contact)
                else speak(if (isHindi) "किस कॉन्टैक्ट को कॉल करना है, नाम बोलें।" else "Say the contact name you want to call.")
            }
            (normalized.contains("call") || normalized.contains("फोन") || normalized.contains("कॉल")) && numberMatch != null -> {
                val number = numberMatch.value.replace(Regex("[\\s-]"), "")
                try {
                    val dial = Intent(Intent.ACTION_DIAL).apply {
                        data = android.net.Uri.parse("tel:$number")
                    }
                    startActivity(dial)
                    speak(if (isHindi) "डायलर खुल गया है। नंबर जाँचकर कॉल बटन खुद दबाएँ।" else "The dialer is open. Check the number and press call yourself.")
                } catch (_: Exception) {
                    speak(if (isHindi) "डायलर नहीं खुल पाया।" else "Could not open the dialer.")
                }
            }
            (normalized.contains("send message") || normalized.contains("संदेश भेज") || normalized.contains("मैसेज भेज")) && numberMatch != null -> {
                val number = numberMatch.value.replace(Regex("[\\s-]"), "")
                val body = normalized.substringAfter("saying", "").ifBlank {
                    normalized.substringAfter("लिखो", "").ifBlank { normalized.substringAfter("बोलो", "") }
                }.trim()
                try {
                    val sms = Intent(Intent.ACTION_SENDTO).apply {
                        data = android.net.Uri.parse("smsto:$number")
                        putExtra("sms_body", body)
                    }
                    startActivity(sms)
                    speak(if (isHindi) "मैसेज ऐप खुल गया है। संदेश जाँचकर खुद भेजें।" else "The messaging app is open. Review the message and send it yourself.")
                } catch (_: Exception) {
                    speak(if (isHindi) "मैसेज ऐप नहीं खुल पाया।" else "Could not open the messaging app.")
                }
            }
            normalized.contains("contacts") || normalized.contains("कॉन्टैक्ट") || normalized.contains("संपर्क") -> {
                try {
                    startActivity(Intent(Intent.ACTION_PICK, android.provider.ContactsContract.Contacts.CONTENT_URI))
                    speak(if (isHindi) "कॉन्टैक्ट चुनने के लिए सूची खुल गई है।" else "Contacts are open. Select a contact.")
                } catch (_: Exception) {
                    speak(if (isHindi) "कॉन्टैक्ट नहीं खुल पाए।" else "Could not open contacts.")
                }
            }
            normalized.contains("settings") || normalized.contains("सेटिंग") -> openSystemScreen(android.provider.Settings.ACTION_SETTINGS)
            normalized.contains("camera") || normalized.contains("कैमरा") -> openSystemScreen(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
            normalized.startsWith("open ") || normalized.contains(" खोलो") || normalized.contains(" खोल दो") || normalized.startsWith("खोलो ") -> {
                val appName = normalized
                    .removePrefix("open ")
                    .removePrefix("खोलो ")
                    .replace(" खोल दो", "")
                    .replace(" खोलो", "")
                    .trim()
                if (appName.isNotBlank()) openInstalledApp(appName)
                else speak(if (isHindi) "किस ऐप को खोलना है, उसका नाम बोलें।" else "Say the name of the app you want to open.")
            }
            normalized.contains("stop") || normalized.contains("बंद") -> stopLiveCamera()
            normalized.contains("start") || normalized.contains("शुरू") -> requestCameraAndStart()
            normalized.contains("scroll down") || normalized.contains("नीचे स्क्रॉल") || normalized.contains("नीचे करो") -> {
                mainScrollView.smoothScrollBy(0, (mainScrollView.height * 0.75f).toInt().coerceAtLeast(300))
                speak(if (isHindi) "नीचे स्क्रॉल कर दिया।" else "Scrolled down.")
            }
            normalized.contains("scroll up") || normalized.contains("ऊपर स्क्रॉल") || normalized.contains("ऊपर करो") -> {
                mainScrollView.smoothScrollBy(0, -(mainScrollView.height * 0.75f).toInt().coerceAtLeast(300))
                speak(if (isHindi) "ऊपर स्क्रॉल कर दिया।" else "Scrolled up.")
            }
            normalized.contains("scroll to top") || normalized.contains("सबसे ऊपर") || normalized.contains("शुरुआत पर जाओ") -> {
                mainScrollView.smoothScrollTo(0, 0)
                speak(if (isHindi) "पेज की शुरुआत पर आ गए।" else "Moved to the top.")
            }
            normalized.contains("scroll to bottom") || normalized.contains("सबसे नीचे") || normalized.contains("अंत में जाओ") -> {
                mainScrollView.post { mainScrollView.fullScroll(View.FOCUS_DOWN) }
                speak(if (isHindi) "पेज के अंत में आ गए।" else "Moved to the bottom.")
            }
            normalized.contains("repeat") || normalized.contains("दोहर") -> {
                if (latestDescription.isNotBlank()) speak(latestDescription)
            }
            normalized.contains("qr") || normalized.contains("क्यूआर") || normalized.contains("बारकोड") -> {
                qrScannerEnabled = !qrScannerEnabled
                if (qrScannerEnabled) requestCameraAndStart()
                speak(if (isHindi) (if (qrScannerEnabled) "लाइव QR स्कैन चालू है।" else "लाइव QR स्कैन बंद है।") else (if (qrScannerEnabled) "Live QR scan is on." else "Live QR scan is off."))
            }
            (normalized.contains("whatsapp") || normalized.contains("व्हाट्सएप")) -> speak(if (isHindi) "व्हाट्सएप, नंबर, मैसेज, फिर संदेश के शब्द बोलें।" else "Say WhatsApp, the number, message, then the message text.")
            normalized.contains("caption") || normalized.contains("कैप्शन") || normalized.contains("लाइव लिख") -> {
                if (isCaptionsRunning) stopLiveCaptions() else startLiveCaptions()
            }
            normalized.contains("read") || normalized.contains("text") || normalized.contains("पढ़") -> imagePicker.launch("image/*")
            normalized.contains("hindi") || normalized.contains("हिंदी") -> {
                isHindi = true
                refreshLanguage()
                speak("हिंदी भाषा चुनी गई है।")
            }
            normalized.contains("english") || normalized.contains("अंग्रेज़ी") -> {
                isHindi = false
                refreshLanguage()
                speak("English selected.")
            }
            else -> speak(if (isHindi) "कमांड समझ नहीं आई। मदद बोलकर कमांड की सूची सुनें।" else "I did not understand. Say help to hear supported commands.")
        }
    }

    private fun callContactByName(name: String) {
        pendingContactName = name.trim()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED)
            contactsPermission.launch(Manifest.permission.READ_CONTACTS)
        else performContactCall(pendingContactName)
    }

    private fun performContactCall(name: String) {
        if (name.isBlank()) return
        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?", arrayOf("%" + name + "%"),
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC")
            if (cursor == null || !cursor.moveToFirst()) { speak(if (isHindi) name + " नाम का कॉन्टैक्ट नहीं मिला।" else "No contact found: " + name); return }
            val ni = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val di = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val number = if (ni >= 0) cursor.getString(ni) else null
            val display = if (di >= 0) cursor.getString(di) else name
            if (number.isNullOrBlank()) { speak(if (isHindi) "नंबर उपलब्ध नहीं है।" else "No phone number available."); return }
            startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + number)))
            speak(if (isHindi) display + " का नंबर डायलर में खुल गया है। जाँचकर कॉल दबाएँ।" else display + " is in the dialer. Check and press call.")
        } catch (_: Exception) { speak(if (isHindi) "कॉन्टैक्ट नहीं खोला जा सका।" else "Could not open contact.") }
        finally { cursor?.close() }
    }

    private fun startSos() {
        val prefs = getSharedPreferences("access360_settings", MODE_PRIVATE)
        val saved = prefs.getString("sos_number", null)
        if (!saved.isNullOrBlank()) {
            try { startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + saved)))
                speak(if (isHindi) "SOS कॉन्टैक्ट डायलर में खुल गया है। कॉल की पुष्टि करें।" else "SOS contact opened in dialer. Confirm the call.") }
            catch (_: Exception) { speak(if (isHindi) "डायलर नहीं खुला।" else "Could not open dialer.") }
            return
        }
        val input = EditText(this).apply { hint = if (isHindi) "इमरजेंसी कॉन्टैक्ट नंबर" else "Emergency contact number"; inputType = android.text.InputType.TYPE_CLASS_PHONE }
        AlertDialog.Builder(this).setTitle(if (isHindi) "SOS नंबर सेट करें" else "Set SOS number")
            .setMessage(if (isHindi) "भरोसेमंद व्यक्ति का नंबर सेव करें।" else "Save a trusted person's number.")
            .setView(input).setNegativeButton(if (isHindi) "रद्द करें" else "Cancel", null)
            .setPositiveButton(if (isHindi) "सेव और डायलर खोलें" else "Save and open dialer") { _, _ ->
                val number = input.text.toString().trim()
                if (number.length < 6) speak(if (isHindi) "सही नंबर डालें।" else "Enter a valid number.")
                else { prefs.edit().putString("sos_number", number).apply(); startSos() }
            }.show()
    }

    private fun openSystemScreen(action: String) {
        try {
            startActivity(Intent(action))
            speak(if (isHindi) "स्क्रीन खोल दी गई है।" else "The screen has been opened.")
        } catch (_: Exception) {
            speak(if (isHindi) "यह स्क्रीन इस फोन पर उपलब्ध नहीं है।" else "This screen is not available on this phone.")
        }
    }

    private fun openInstalledApp(requestedName: String) {
        try {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val matches = packageManager.queryIntentActivities(launcherIntent, 0)
            val match = matches.firstOrNull { info ->
                info.loadLabel(packageManager).toString().lowercase(Locale.ROOT).contains(requestedName)
            }
            if (match == null) {
                speak(if (isHindi) "यह ऐप नहीं मिला। ऐप का नाम फिर से बोलें।" else "I could not find that app. Please say its name again.")
                return
            }
            val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(
                match.activityInfo.packageName, match.activityInfo.name
            )
            startActivity(launch)
            speak(if (isHindi) "${match.loadLabel(packageManager)} खोल रहे हैं।" else "Opening ${match.loadLabel(packageManager)}.")
        } catch (_: Exception) {
            speak(if (isHindi) "ऐप नहीं खुल पाया।" else "Could not open that app.")
        }
    }
    private fun showMessage(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
        }
    }

    override fun onPause() {
        // Stop camera and microphone processing when the app leaves the foreground.
        if (isAssistanceRunning) stopLiveCamera()
        if (isCaptionsRunning) stopLiveCaptions()
        super.onPause()
    }

    override fun onDestroy() {
        cameraProvider?.unbindAll()
        stopLiveCaptions()
        cameraExecutor.shutdown()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}