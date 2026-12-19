package com.access360.ai

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var extractedText = ""
    private var hindi = false
    private lateinit var output: TextView
    private lateinit var title: TextView
    private lateinit var scanButton: Button
    private lateinit var readButton: Button
    private lateinit var labelButton: Button
    private lateinit var speechButton: Button
    private lateinit var languageButton: Button

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val image = InputImage.fromFilePath(this, uri)
                recognizeText(image)
                recognizeLabels(image)
            } catch (e: Exception) {
                showMessage(if (hindi) "चित्र नहीं खुल पाया।" else "Could not open image.")
            }
        }
    }

    private val cameraCapture = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) {
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizeText(image)
            recognizeLabels(image)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildScreen()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 28)
            setBackgroundColor(0xFFF4F7FC.toInt())
        }
        title = TextView(this).apply {
            textSize = 30f
            setTextColor(0xFF123A70.toInt())
            gravity = Gravity.CENTER
            text = "Access360 AI"
        }
        val subtitle = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(0xFF52657D.toInt())
            text = "Accessibility assistant • सहायक ऐप"
        }
        output = TextView(this).apply {
            textSize = 17f
            setTextColor(0xFF18283D.toInt())
            setPadding(16, 20, 16, 20)
            setBackgroundColor(0xFFFFFFFF.toInt())
            text = getWelcome()
        }
        languageButton = makeButton("हिंदी / English") { hindi = !hindi; refreshLabels() }
        scanButton = makeButton("Scan text / टेक्स्ट स्कैन") { imagePicker.launch("image/*") }
        val cameraButton = makeButton("Use camera / कैमरा") { cameraCapture.launch(null) }
        readButton = makeButton("Read aloud / बोलकर सुनें") { readText() }
        labelButton = makeButton("Describe image / चित्र पहचानें") { imagePicker.launch("image/*") }
        speechButton = makeButton("Speech captions / आवाज़ से लिखें") { startSpeechRecognition() }

        listOf(title, subtitle, languageButton, scanButton, cameraButton, readButton,
            labelButton, speechButton, output).forEach { view ->
            root.addView(view, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                if (view is Button) ViewGroup.LayoutParams.WRAP_CONTENT else ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 14 })
        }
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 16f
            setOnClickListener { action() }
        }

    private fun getWelcome() = if (hindi)
        "Access360 AI में आपका स्वागत है। कोई विकल्प चुनें।"
    else "Welcome to Access360 AI. Choose a feature to get started."

    private fun refreshLabels() {
        scanButton.text = if (hindi) "टेक्स्ट स्कैन करें" else "Scan text"
        readButton.text = if (hindi) "आवाज़ में पढ़ें" else "Read aloud"
        labelButton.text = if (hindi) "चित्र के ऑब्जेक्ट पहचानें" else "Identify image objects"
        speechButton.text = if (hindi) "आवाज़ को टेक्स्ट में बदलें" else "Speech to text"
        output.text = if (extractedText.isBlank()) getWelcome() else extractedText
    }

    private fun recognizeText(image: InputImage) {
        output.text = if (hindi) "टेक्स्ट पढ़ा जा रहा है…" else "Scanning text…"
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
            .addOnSuccessListener { result ->
                extractedText = result.text
                output.text = if (extractedText.isBlank())
                    (if (hindi) "कोई टेक्स्ट नहीं मिला।" else "No text found.")
                else extractedText
            }
            .addOnFailureListener {
                showMessage(if (hindi) "टेक्स्ट स्कैन नहीं हुआ।" else "Text scan failed.")
            }
    }

    private fun recognizeLabels(image: InputImage) {
        val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
        labeler.process(image)
            .addOnSuccessListener { labels ->
                if (labels.isNotEmpty()) {
                    val summary = labels.take(6).joinToString("\n") {
                        "• ${it.text} (${(it.confidence * 100).toInt()}%)"
                    }
                    output.append("\n\n" + (if (hindi) "संभावित पहचान:" else "Possible image labels:") + "\n" + summary)
                }
                labeler.close()
            }
            .addOnFailureListener { labeler.close() }
    }

    private fun readText() {
        val text = if (extractedText.isNotBlank()) extractedText else output.text.toString()
        if (text.isBlank()) {
            showMessage(if (hindi) "पहले टेक्स्ट स्कैन करें।" else "Scan some text first.")
            return
        }
        val locale = if (hindi) Locale("hi", "IN") else Locale.US
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            showMessage(if (hindi) "इस भाषा की आवाज़ डिवाइस में उपलब्ध नहीं है।" else "This voice is not installed on your device.")
            return
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "access360-read")
    }

    private fun startSpeechRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showMessage(if (hindi) "इस डिवाइस पर स्पीच रिकग्निशन उपलब्ध नहीं है।" else "Speech recognition is unavailable on this device.")
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (hindi) "hi-IN" else "en-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (hindi) "अब बोलें" else "Speak now")
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    showMessage(if (hindi) "आवाज़ पहचान नहीं पाए। दोबारा कोशिश करें।" else "Could not recognize speech. Please try again.")
                }
                override fun onResults(results: Bundle?) {
                    val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!words.isNullOrEmpty()) {
                        extractedText = words[0]
                        output.text = extractedText
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            recognizer.startListening(intent)
        }
    }

    private fun showMessage(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            showMessage("Text-to-Speech could not start.")
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
