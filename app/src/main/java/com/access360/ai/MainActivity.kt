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
import android.app.role.RoleManager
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
    companion object { const val EXTRA_START_VOICE_COMMAND = "com.access360.ai.START_VOICE_COMMAND" }
    private var tts: TextToSpeech? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var isAssistanceRunning = false
    private var cameraStartPending = false
    private var isHindi = false
    private var lastSpokenLabel = ""
    private var lastSpokenAt = 0L
    private var lastOcrAt = 0L
    private var lastOcrText = ""
    private var latestDescription = ""
    private var speechRecognizer: SpeechRecognizer? = null
    private var isCaptionsRunning = false
    private var pendingCaptionsStart = false
    private var pendingWakeStart = false
    private lateinit var wakeButton: Button
    private lateinit var assistantButton: Button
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
    private lateinit var commandButton: Button
    private lateinit var screenReadButton: Button
    private lateinit var repeatButton: Button
    private lateinit var readButton: Button
    private lateinit var qrButton: Button
    private lateinit var voiceButton: Button
    private lateinit var sosButton: Button
    private lateinit var medicationButton: Button
    private lateinit var captionsView: TextView
    private var captionReceiverRegistered = false
    private val captionReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val caption = intent?.getStringExtra(LiveCaptionService.EXTRA_CAPTION)
            if (!caption.isNullOrBlank()) captionsView.text = caption
        }
    }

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
            } else if (pendingWakeStart) {
                pendingWakeStart = false
                startHeyAccess()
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
        if (result.resultCode == RESULT_OK && !spoken.isNullOrBlank()) {
            handleVoiceCommand(spoken.lowercase(Locale.ROOT))
        } else {
            speak(if (isHindi) "आवाज़ साफ़ नहीं मिली। माइक्रोफोन अनुमति और इंटरनेट या स्पीच सेवा जाँचें, फिर दोबारा कोशिश करें।" else "I couldn't hear a clear command. Check microphone permission and your speech service or internet, then try again.")
        }
        ensureWakeListeningAfterCommand()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tts = TextToSpeech(this, this)
        buildScreen()
        handleWakeIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWakeIntent(intent)
    }

    private fun handleWakeIntent(source: Intent?) {
        val wakeTriggered = source?.getBooleanExtra(HeyAccessService.EXTRA_WAKE_TRIGGERED, false) == true ||
            source?.getBooleanExtra(Access360VoiceInteractionService.EXTRA_ACCESS_WAKE, false) == true
        val assistantInvoked = source?.getBooleanExtra(EXTRA_START_VOICE_COMMAND, false) == true
        if (wakeTriggered || assistantInvoked) {
            pauseHeyAccessForCommand()
            source?.removeExtra(HeyAccessService.EXTRA_WAKE_TRIGGERED)
            source?.removeExtra(Access360VoiceInteractionService.EXTRA_ACCESS_WAKE)
            source?.removeExtra(EXTRA_START_VOICE_COMMAND)
            Handler(Looper.getMainLooper()).postDelayed({
                if (!isFinishing && !isDestroyed) listenForCommand()
            }, 1000)
        }
    }

    private fun requestDefaultAssistant() {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                if (roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                    speak(if (isHindi) "Access360 पहले से डिफॉल्ट असिस्टेंट है।" else "Access360 is already your default assistant.")
                } else {
                    startActivityForResult(roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT), 3609)
                }
                return
            }
        }
        try {
            startActivity(Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS))
        } catch (_: Exception) {
            speak(if (isHindi) "डिफॉल्ट असिस्टेंट सेटिंग नहीं खुली।" else "Default assistant settings could not be opened.")
        }
    }

    private fun buildScreen() {
        val page = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(0xFFF3F6FA.toInt())
            contentDescription = if (isHindi) "Access360 मुख्य स्क्रीन" else "Access360 main screen"
        }
        mainScrollView = page
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 28)
            setBackgroundColor(0xFFF3F6FA.toInt())
        }

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 22)
            background = rounded(0xFF102B46.toInt(), 24)
            contentDescription = "Access360 AI"
        }
        val title = TextView(this).apply {
            text = "Access360 AI"
            textSize = 30f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER_VERTICAL
            contentDescription = "Access360 AI accessibility assistant"
        }
        val subtitle = TextView(this).apply {
            text = if (isHindi) "आपकी आवाज़, आपकी पहुँच" else "Your world, more accessible"
            textSize = 16f
            setTextColor(0xFFD8E8F6.toInt())
            setPadding(0, 6, 0, 16)
        }
        languageButton = button("हिंदी  |  English") {
            isHindi = !isHindi
            refreshLanguage()
            languageButton.text = if (isHindi) "हिंदी  |  English" else "हिंदी  |  English"
        }.apply {
            background = rounded(0xFF244867.toInt(), 14)
            setTextColor(0xFFFFFFFF.toInt())
        }
        hero.addView(title)
        hero.addView(subtitle)
        hero.addView(languageButton)
        root.addView(hero, matchWidth())

        root.addView(sectionTitle(if (isHindi) "लाइव सहायता" else "LIVE ASSISTANCE"))
        val cameraPanel = panel()
        previewView = PreviewView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 250)
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            contentDescription = if (isHindi) "पीछे वाले कैमरे का लाइव दृश्य" else "Rear camera live preview"
            background = rounded(0xFF182B3D.toInt(), 18)
        }
        statusView = TextView(this).apply {
            text = if (isHindi) "कैमरा बंद है" else "Camera is off"
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(0xFF155E75.toInt())
            setPadding(2, 12, 2, 8)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        startButton = button(if (isHindi) "लाइव सहायता शुरू करें" else "Start live assistance") {
            if (isAssistanceRunning) stopLiveCamera() else requestCameraAndStart()
        }.apply {
            background = rounded(0xFF087E8B.toInt(), 18)
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 19f
            minHeight = 64
        }
        val cameraNote = TextView(this).apply {
            text = if (isHindi) "सहायता शुरू होते ही पीछे वाला कैमरा अपने-आप वस्तुओं की पहचान और उनकी छवि में स्थिति बताने की कोशिश करेगा।" else "When assistance starts, the rear camera automatically looks for objects and describes their image position."
            textSize = 14f
            setTextColor(0xFF425466.toInt())
            setPadding(2, 10, 2, 2)
        }
        cameraPanel.addView(previewView)
        cameraPanel.addView(statusView)
        cameraPanel.addView(startButton)
        cameraPanel.addView(cameraNote)
        root.addView(cameraPanel, matchWidth())

        root.addView(sectionTitle(if (isHindi) "सहायक टूल" else "ASSISTIVE TOOLS"))
        val toolsPanel = panel()
        commandButton = button(if (isHindi) "🎙  आवाज़ से कमांड दें" else "🎙  Speak a command") { listenForCommand() }
        screenReadButton = button(if (isHindi) "📖  स्क्रीन रीडर चालू करें" else "📖  Enable screen reading") { openScreenReaderSettings() }
        repeatButton = button(if (isHindi) "🔊  आखिरी जानकारी दोहराएँ" else "🔊  Repeat last description") {
            if (latestDescription.isNotBlank()) speak(latestDescription)
            else speak(if (isHindi) "अभी कोई विवरण उपलब्ध नहीं है।" else "No description is available yet.")
        }
        readButton = button(if (isHindi) "📝  तस्वीर से टेक्स्ट पढ़ें" else "📝  Read text from an image") { imagePicker.launch("image/*") }
        qrButton = button(if (isHindi) "▦  QR / बारकोड स्कैन" else "▦  Scan QR / barcode") {
            qrScannerEnabled = !qrScannerEnabled
            if (qrScannerEnabled) { lastScannedCode = ""; requestCameraAndStart() }
            speak(if (isHindi) (if (qrScannerEnabled) "लाइव QR स्कैन चालू है।" else "लाइव QR स्कैन बंद है।")
                else (if (qrScannerEnabled) "Live QR scan is on." else "Live QR scan is off."))
        }
        voiceButton = button(if (isHindi) "🗣  आवाज़ सेटिंग" else "🗣  Voice settings") { chooseMaleVoice(true) }
        wakeButton = button(if (isHindi) "🎧  Hey Access चालू करें" else "🎧  Enable Hey Access") {
            if (HeyAccessService.isRunning) stopHeyAccess() else {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    pendingWakeStart = true
                    microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                } else startHeyAccess()
            }
        }
        assistantButton = button(if (isHindi) "⭐  Default Assistant सेट करें" else "⭐  Set as default assistant") {
            requestDefaultAssistant()
        }
        sosButton = button(if (isHindi) "🆘  SOS / इमरजेंसी कॉन्टैक्ट" else "🆘  SOS / Emergency contact") { startSos() }.apply {
            background = rounded(0xFF9F2D36.toInt(), 16)
            setTextColor(0xFFFFFFFF.toInt())
        }
        // Compact two-column tile flow keeps the dashboard clear and touch-friendly.
        val tileRows = listOf(
            listOf(commandButton, screenReadButton),
            listOf(readButton, qrButton),
            listOf(repeatButton, voiceButton),
            listOf(wakeButton),
            listOf(assistantButton),
            listOf(sosButton)
        )
        val tileColors = listOf(
            0xFFE7F3F5.toInt(), 0xFFEAF0FB.toInt(),
            0xFFF0ECFA.toInt(), 0xFFEAF5EE.toInt(),
            0xFFFFF3E5.toInt(), 0xFFE9F2FA.toInt(),
            0xFFFCEAEC.toInt()
        )
        var tileIndex = 0
        tileRows.forEach { rowButtons ->
            val tileRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            rowButtons.forEach { tile ->
                val tileColor = tileColors[tileIndex % tileColors.size]
                tile.apply {
                    textSize = 14f
                    minHeight = 104
                    gravity = Gravity.CENTER
                    setPadding(10, 14, 10, 14)
                    setTextColor(0xFF183047.toInt())
                    typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                    background = rounded(tileColor, 20)
                    isAllCaps = false
                    contentDescription = text.toString()
                }
                val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    val margin = (5 * resources.displayMetrics.density).toInt()
                    setMargins(margin, margin, margin, margin)
                }
                tileRow.addView(tile, params)
                tileIndex++
            }
            if (rowButtons.size == 1) {
                val spacer = View(this)
                tileRow.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
            }
            toolsPanel.addView(tileRow, matchWidth())
        }
        root.addView(toolsPanel, matchWidth())

        root.addView(sectionTitle(if (isHindi) "लाइव कैप्शन" else "LIVE CAPTIONS"))
        val captionsPanel = panel()
        captionsButton = button(if (isHindi) "लाइव कैप्शन शुरू करें" else "Start live captions") {
            if (isCaptionsRunning) stopLiveCaptions() else startLiveCaptions()
        }.apply {
            background = rounded(0xFF2456A6.toInt(), 16)
            setTextColor(0xFFFFFFFF.toInt())
        }
        captionsView = TextView(this).apply {
            textSize = 21f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            setTextColor(0xFF152536.toInt())
            setPadding(18, 18, 18, 18)
            background = rounded(0xFFEAF1F8.toInt(), 16)
            text = if (isHindi) "लाइव कैप्शन यहाँ दिखेंगे" else "Live captions will appear here"
            contentDescription = if (isHindi) "लाइव कैप्शन" else "Live captions"
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            minHeight = 96
        }
        captionsPanel.addView(captionsButton, matchWidth())
        captionsPanel.addView(captionsView, matchWidth())
        root.addView(captionsPanel, matchWidth())

        root.addView(sectionTitle(if (isHindi) "अतिरिक्त" else "MORE"))
        val morePanel = panel()
        medicationButton = button(if (isHindi) "⏰  दवा का रिमाइंडर सेट करें" else "⏰  Set medication reminder") {
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            showMedicationReminderDialog()
        }
        morePanel.addView(medicationButton, matchWidth())
        root.addView(morePanel, matchWidth())

        root.addView(sectionTitle(if (isHindi) "आखिरी जानकारी और सुरक्षा" else "LATEST DESCRIPTION & SAFETY"))
        val infoPanel = panel()
        descriptionView = TextView(this).apply {
            textSize = 17f
            setTextColor(0xFF17283D.toInt())
            setPadding(18, 18, 18, 18)
            background = rounded(0xFFEAF1F8.toInt(), 16)
            text = welcomeText()
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        infoPanel.addView(descriptionView, matchWidth())
        root.addView(infoPanel, matchWidth())

        page.addView(root)
        setContentView(page)
    }

    private fun rounded(color: Int, radiusDp: Int): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusDp * resources.displayMetrics.density
        }

    private fun matchWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply {
        bottomMargin = (10 * resources.displayMetrics.density).toInt()
    }

    private fun panel() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(14, 14, 14, 14)
        background = rounded(0xFFFFFFFF.toInt(), 22)
        elevation = 2f * resources.displayMetrics.density
    }

    private fun sectionTitle(text: String) = TextView(this).apply {
        this.text = text
        textSize = 13f
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        setTextColor(0xFF486176.toInt())
        setPadding(4, 18, 4, 10)
        letterSpacing = 0.08f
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
            minHeight = 58
            isAllCaps = false
            gravity = Gravity.CENTER
            setTextColor(0xFF153047.toInt())
            background = rounded(0xFFEAF1F8.toInt(), 16)
            contentDescription = label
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
        commandButton.text = if (isHindi) "🎙  आवाज़ से कमांड दें" else "🎙  Speak a command"
        screenReadButton.text = if (isHindi) "📖  स्क्रीन रीडर चालू करें" else "📖  Enable screen reading"
        repeatButton.text = if (isHindi) "🔊  आखिरी जानकारी दोहराएँ" else "🔊  Repeat last description"
        readButton.text = if (isHindi) "📝  तस्वीर से टेक्स्ट पढ़ें" else "📝  Read text from an image"
        qrButton.text = if (isHindi) "▦  QR / बारकोड स्कैन" else "▦  Scan QR / barcode"
        voiceButton.text = if (isHindi) "🗣  आवाज़ सेटिंग" else "🗣  Voice settings"
        wakeButton.text = if (HeyAccessService.isRunning) (if (isHindi) "⏹  Hey Access बंद करें" else "⏹  Disable Hey Access") else (if (isHindi) "🎧  Hey Access चालू करें" else "🎧  Enable Hey Access")
        sosButton.text = if (isHindi) "🆘  SOS / इमरजेंसी कॉन्टैक्ट" else "🆘  SOS / Emergency contact"
        medicationButton.text = if (isHindi) "⏰  दवा का रिमाइंडर सेट करें" else "⏰  Set medication reminder"
        captionsView.text = if (isCaptionsRunning) captionsView.text else if (isHindi) "लाइव कैप्शन यहाँ दिखेंगे" else "Live captions will appear here"
        captionsButton.text = if (isCaptionsRunning) (if (isHindi) "लाइव कैप्शन बंद करें" else "Stop live captions") else (if (isHindi) "लाइव कैप्शन शुरू करें" else "Start live captions")
        chooseMaleVoice(false)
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
        if (isAssistanceRunning || cameraStartPending) return
        cameraStartPending = true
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
                cameraStartPending = false
                isAssistanceRunning = true
                getSharedPreferences("access360_settings", MODE_PRIVATE).edit().putBoolean("auto_monitor_enabled", true).apply()
                startButton.text = if (isHindi) "सहायता बंद करें" else "Stop assistance"
                statusView.text = if (isHindi) "लाइव कैमरा चालू है" else "Live camera is on"
                // Keep camera startup quiet; only announce newly detected scene information.
            } catch (_: Exception) {
                cameraStartPending = false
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
            val observations = objects.sortedByDescending { it.boundingBox.width() * it.boundingBox.height() }.take(3).map { item ->
                val label = item.labels.maxByOrNull { it.confidence }?.let { if (it.confidence >= 0.55f) it.text else null } ?: if (isHindi) "वस्तु" else "object"
                val x = item.boundingBox.centerX()
                val zone = if (x < proxy.width / 3f) { if (isHindi) "बाईं ओर" else "left" } else if (x > proxy.width * 2f / 3f) { if (isHindi) "दाईं ओर" else "right" } else { if (isHindi) "बीच में" else "centre" }
                label + "-" + zone
            }
            if (observations.isNotEmpty()) {
                val key = observations.joinToString("|")
                val nowMs = System.currentTimeMillis()
                if (key != lastSpokenLabel || nowMs - lastSpokenAt > 6500L) {
                    lastSpokenLabel = key
                    lastSpokenAt = nowMs
                    val description = if (isHindi) "कैमरे की छवि में: " + observations.joinToString(", ") + "। दूरी या सुरक्षित रास्ते की पुष्टि नहीं हो सकती।" else "In the camera image: " + observations.joinToString(", ") + ". Distance and route safety are unknown."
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
        cameraStartPending = false
        isAssistanceRunning = false
        getSharedPreferences("access360_settings", MODE_PRIVATE).edit().putBoolean("auto_monitor_enabled", false).apply()
        startButton.text = if (isHindi) "सहायता शुरू करें" else "Start assistance"
        statusView.text = if (isHindi) "कैमरा बंद है" else "Camera is off"
        speak(if (isHindi) "लाइव सहायता बंद है।" else "Live assistance is off.")
    }

    private fun speak(text: String) {
        val engine = tts ?: return
        chooseMaleVoice(false)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "access360-guidance")
    }

    private fun listenForCommand() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        launchVoiceCommand()
    }

    private fun launchVoiceCommand() {
        pauseHeyAccessForCommand()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            ensureWakeListeningAfterCommand()
            speak(if (isHindi) "इस फोन में कोई स्पीच रिकग्निशन ऐप उपलब्ध नहीं है। Google ऐप या स्पीच सर्विस अपडेट करें।" else "No speech recognition app is available. Update or install a speech recognition service such as Google.")
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isHindi) "hi-IN" else "en-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (isHindi) "hi-IN" else "en-IN")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (isHindi) "कमांड बोलें" else "Say a command")
        }
        try {
            voiceCommand.launch(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            speak(if (isHindi) "वॉइस कमांड ऐप नहीं खुला। Google ऐप में माइक्रोफोन और स्पीच अनुमति चालू करें।" else "The voice command screen could not open. Enable microphone and speech access for your Google app.")
            ensureWakeListeningAfterCommand()
        } catch (_: SecurityException) {
            speak(if (isHindi) "माइक्रोफोन की अनुमति नहीं मिली।" else "Microphone permission is missing.")
            ensureWakeListeningAfterCommand()
        } catch (_: Exception) {
            speak(if (isHindi) "वॉइस कमांड शुरू नहीं हो पाई। दोबारा कोशिश करें।" else "Voice command could not start. Please try again.")
            ensureWakeListeningAfterCommand()
        }
    }

    private fun startLiveCaptions() {
        pauseHeyAccessForCommand()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { speak(if (isHindi) "इस फोन पर स्पीच रिकग्निशन उपलब्ध नहीं है।" else "Speech recognition is unavailable on this phone."); return }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { pendingCaptionsStart = true; microphonePermission.launch(Manifest.permission.RECORD_AUDIO); return }
        try {
            val serviceIntent = Intent(this, LiveCaptionService::class.java).putExtra(LiveCaptionService.EXTRA_LANGUAGE, if (isHindi) "hi-IN" else "en-IN")
            ContextCompat.startForegroundService(this, serviceIntent)
            isCaptionsRunning = true
            captionsButton.text = if (isHindi) "लाइव कैप्शन बंद करें" else "Stop live captions"
            statusView.text = if (isHindi) "बैकग्राउंड कैप्शन चालू हैं" else "Background captions are running"
        } catch (_: Exception) { isCaptionsRunning = false; speak(if (isHindi) "बैकग्राउंड कैप्शन शुरू नहीं हो पाए।" else "Could not start background captions.") }
    }

    private fun stopLiveCaptions() {
        stopService(Intent(this, LiveCaptionService::class.java))
        isCaptionsRunning = false
        captionsButton.text = if (isHindi) "लाइव कैप्शन शुरू करें" else "Start live captions"
        statusView.text = if (isHindi) "कैप्शन बंद हैं" else "Captions are off"
        ensureWakeListeningAfterCommand()
    }

    private fun pauseHeyAccessForCommand() {
        if (HeyAccessService.isRunning) {
            stopService(Intent(this, HeyAccessService::class.java))
            if (::wakeButton.isInitialized) wakeButton.text = if (isHindi) "🎧  Hey Access चालू करें" else "🎧  Enable Hey Access"
        }
    }

    private fun ensureWakeListeningAfterCommand() {
        captionHandler.postDelayed({
            val enabled = getSharedPreferences("access360_settings", MODE_PRIVATE).getBoolean("hey_access_enabled", false)
            if (enabled && !isCaptionsRunning && !isFinishing && !isDestroyed &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
                !HeyAccessService.isRunning) {
                startHeyAccess()
            }
        }, 1500L)
    }

    private fun startHeyAccess() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak(if (isHindi) "स्पीच सेवा उपलब्ध नहीं है।" else "Speech recognition service is unavailable.")
            return
        }
        try {
            val serviceIntent = Intent(this, HeyAccessService::class.java).putExtra(HeyAccessService.EXTRA_LANGUAGE, if (isHindi) "hi-IN" else "en-IN")
            ContextCompat.startForegroundService(this, serviceIntent)
            getSharedPreferences("access360_settings", MODE_PRIVATE).edit().putBoolean("hey_access_enabled", true).apply()
            wakeButton.text = if (isHindi) "⏹  Hey Access बंद करें" else "⏹  Disable Hey Access"
            statusView.text = if (isHindi) "Hey Access सुन रहा है — रोकने के लिए नोटिफिकेशन का उपयोग करें" else "Hey Access is listening — use its notification to stop"
        } catch (_: Exception) { speak(if (isHindi) "Hey Access शुरू नहीं हो पाया।" else "Could not start Hey Access.") }
    }

    private fun stopHeyAccess() {
        stopService(Intent(this, HeyAccessService::class.java))
        getSharedPreferences("access360_settings", MODE_PRIVATE).edit().putBoolean("hey_access_enabled", false).apply()
        if (::wakeButton.isInitialized) wakeButton.text = if (isHindi) "🎧  Hey Access चालू करें" else "🎧  Enable Hey Access"
        statusView.text = if (isHindi) "Hey Access बंद है" else "Hey Access is off"
    }

    private fun handleVoiceCommand(command: String) {
        val cleanedCommand = command.lowercase(Locale.ROOT).trim()
            // Remove the wake phrase before routing the actual command.
            .replace(Regex("^(hey[, ]+access|hey\\s+access|हे\\s*एक्सेस|है\\s*एक्सेस)[,\\s:!-]*"), "")
            .replace(Regex("^(hey\\s+)?(access\\s*360|access360|एक्सेस\\s*360|एक्सेस\\s*थ्री\\s*सिक्स्टी)[,\\s:!-]*"), "")
            .trim()
        val normalized = cleanedCommand.map { ch ->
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
                    "You can say: start assistance, scroll up or down, go to top or bottom, start captions, scan QR, SOS, call a contact by name, repeat, switch language, or open an app by name.")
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
            normalized.contains("google search") || normalized.startsWith("search ") || normalized.contains("गूगल सर्च") || normalized.contains("सर्च करो") -> {
                val query = normalized.replace("google search", "").replace("search", "")
                    .replace("गूगल सर्च", "").replace("सर्च करो", "").trim()
                openGoogleSearch(query)
            }
            (normalized.contains("screen") && (normalized.contains("read") || normalized.contains("what is on")) ||
                normalized.contains("स्क्रीन") && (normalized.contains("पढ़") || normalized.contains("क्या दिख"))) -> {
                sendBroadcast(Intent(ScreenReaderService.ACTION_READ_SCREEN).setPackage(packageName))
                speak(if (isHindi) "स्क्रीन की जानकारी पढ़ने का अनुरोध भेज दिया है।" else "Reading the current screen on request.")
            }
            normalized.contains("enable screen reader") || normalized.contains("स्क्रीन रीडर चालू") -> openScreenReaderSettings()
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
            (normalized.contains("stop") || normalized.contains("बंद")) && !(normalized.contains("caption") || normalized.contains("कैप्शन")) -> stopLiveCamera()
            (normalized.contains("start") || normalized.contains("शुरू")) && !(normalized.contains("caption") || normalized.contains("कैप्शन")) -> requestCameraAndStart()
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
                if (normalized.contains("stop") || normalized.contains("बंद")) stopLiveCaptions() else if (isCaptionsRunning) stopLiveCaptions() else startLiveCaptions()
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

    private fun openGoogleSearch(query: String) {
        try {
            val search = Intent(Intent.ACTION_WEB_SEARCH).apply {
                if (query.isNotBlank()) putExtra(android.app.SearchManager.QUERY, query)
            }
            startActivity(search)
            speak(if (isHindi) "गूगल सर्च खोल रहे हैं।" else "Opening Google Search.")
        } catch (_: Exception) {
            openInstalledApp("google")
        }
    }

    private fun openScreenReaderSettings() {
        val enabled = android.provider.Settings.Secure.getString(
            contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val component = android.content.ComponentName(this, ScreenReaderService::class.java).flattenToString()
        if (enabled.contains(component, ignoreCase = true)) {
            speak(if (isHindi) "स्क्रीन रीडर चालू है। अब जिस आइटम पर जाएँगे, वही पढ़ा जाएगा।" else "Screen reader is enabled. It will read only the item you focus on.")
        } else {
            speak(if (isHindi) "स्क्रीन रीडर चालू करने के लिए अगली सेटिंग में Access360 Screen Reader चुनें और अनुमति दें।" else "In the next settings screen, select Access360 Screen Reader and allow it.")
        }
        try {
            startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Exception) {
            showMessage(if (isHindi) "Accessibility सेटिंग नहीं खुली। फोन की Settings में Accessibility खोलें।" else "Could not open Accessibility settings. Open Accessibility from phone Settings.")
        }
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
        val name = requestedName.lowercase(Locale.ROOT).trim()
            .removePrefix("the ").replace(" app", "").replace(" ऐप", "").trim()
        val knownPackages = when {
            name.contains("whatsapp") || name.contains("व्हाट्सएप") -> listOf("com.whatsapp", "com.whatsapp.w4b")
            name.contains("youtube") || name.contains("यूट्यूब") -> listOf("com.google.android.youtube")
            name == "google" || name.contains("गूगल") -> listOf("com.google.android.googlequicksearchbox")
            name.contains("chrome") || name.contains("क्रोम") -> listOf("com.android.chrome")
            name.contains("maps") || name.contains("मैप") -> listOf("com.google.android.apps.maps")
            name.contains("gmail") -> listOf("com.google.android.gm")
            else -> emptyList()
        }
        try {
            for (pkg in knownPackages) {
                val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    startActivity(launchIntent)
                    speak(if (isHindi) "ऐप खोल रहे हैं।" else "Opening app.")
                    return
                }
            }
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val matches = packageManager.queryIntentActivities(launcherIntent, 0)
            val match = matches.firstOrNull { info ->
                val label = info.loadLabel(packageManager).toString().lowercase(Locale.ROOT)
                label.contains(name) || name.contains(label)
            }
            if (match != null) {
                val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setClassName(match.activityInfo.packageName, match.activityInfo.name)
                startActivity(launch)
                speak(if (isHindi) "ऐप खोल रहे हैं।" else "Opening app.")
                return
            }
            speak(if (isHindi) "यह ऐप इंस्टॉल नहीं मिला। Play Store से इंस्टॉल करें या ऐप का सही नाम बोलें।" else "That app does not appear to be installed. Install it or say its exact name.")
        } catch (_: Exception) {
            speak(if (isHindi) "ऐप नहीं खुल पाया। फोन में ऐप इंस्टॉल है या नहीं जाँचें।" else "Could not open the app. Check whether it is installed.")
        }
    }
    private fun showMessage(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            chooseMaleVoice(false)
            speak(if (isHindi)
                "Access360 खुल गया है। बताइए, आप क्या करना चाहते हैं?"
            else
                "Access360 is ready. What would you like to do?")
        }
    }

    private fun chooseMaleVoice(showFeedback: Boolean) {
        val engine = tts ?: return
        val locale = if (isHindi) Locale("hi", "IN") else Locale.US
        val languageResult = engine.setLanguage(locale)
        if (languageResult == TextToSpeech.LANG_MISSING_DATA || languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (showFeedback) showMessage(if (isHindi) "इस भाषा की आवाज़ फोन में उपलब्ध नहीं है।" else "This language voice is not available on this phone.")
            return
        }
        val matching = engine.voices.orEmpty().filter { it.locale.language == locale.language }
        val male = matching.firstOrNull { voice ->
            voice.features.any { it.equals("gender=male", true) || it.equals("male", true) } ||
                voice.name.contains("male", ignoreCase = true)
        }
        if (male != null) engine.voice = male
        if (showFeedback) {
            val message = if (male != null) {
                if (isHindi) "उपलब्ध पुरुष आवाज़ चुनी गई है।" else "An available male voice has been selected."
            } else {
                if (isHindi) "इस भाषा के लिए पुरुष आवाज़ नहीं मिली। फोन की डिफ़ॉल्ट आवाज़ इस्तेमाल होगी।" else "No male voice was found for this language. The phone's default voice will be used."
            }
            showMessage(message)
            speak(if (isHindi) "आवाज़ सेटिंग अपडेट हो गई है।" else "Voice setting updated.")
        }
    }

    override fun onResume() {
        super.onResume()
        if (!captionReceiverRegistered) {
            ContextCompat.registerReceiver(this, captionReceiver, android.content.IntentFilter(LiveCaptionService.ACTION_CAPTION), ContextCompat.RECEIVER_NOT_EXPORTED)
            captionReceiverRegistered = true
        }
        val latest = getSharedPreferences("access360_captions", MODE_PRIVATE).getString("latest_caption", null)
        if (!latest.isNullOrBlank()) captionsView.text = latest
        isCaptionsRunning = LiveCaptionService.isRunning
        captionsButton.text = if (isCaptionsRunning) (if (isHindi) "लाइव कैप्शन बंद करें" else "Stop live captions") else (if (isHindi) "लाइव कैप्शन शुरू करें" else "Start live captions")
        if (::wakeButton.isInitialized) wakeButton.text = if (HeyAccessService.isRunning) (if (isHindi) "⏹  Hey Access बंद करें" else "⏹  Disable Hey Access") else (if (isHindi) "🎧  Hey Access चालू करें" else "🎧  Enable Hey Access")
        val autoMonitor = getSharedPreferences("access360_settings", MODE_PRIVATE).getBoolean("auto_monitor_enabled", false)
        if (autoMonitor && !isAssistanceRunning && !cameraStartPending) requestCameraAndStart()
    }

    override fun onPause() {
        if (captionReceiverRegistered) { unregisterReceiver(captionReceiver); captionReceiverRegistered = false }
        if (isAssistanceRunning) {
            cameraProvider?.unbindAll()
            isAssistanceRunning = false
            statusView.text = if (isHindi) "ऐप पीछे होने पर कैमरा रुका है" else "Camera paused while app is in background"
        }
        super.onPause()
    }

    override fun onDestroy() {
        cameraProvider?.unbindAll()
        cameraExecutor.shutdown()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

