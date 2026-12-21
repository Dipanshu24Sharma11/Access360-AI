package com.access68.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private var voiceResult: ((String) -> Unit)? = null
    private val voiceLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            voiceResult?.invoke(text)
        }
    }
    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { text ->
                    val value = text.text.ifBlank { "No readable text found." }
                    setContent { MaterialTheme { OcrResultScreen(value) { showMain() } } }
                }
                .addOnFailureListener { Toast.makeText(this, "OCR failed: ${it.localizedMessage}", Toast.LENGTH_LONG).show() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status -> if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault() }
        showMain()
    }

    private fun showMain() {
        setContent { MaterialTheme { Access68Screen(
            onVoice = { callback ->
                voiceResult = callback
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Access68")
                }
                try { voiceLauncher.launch(intent) } catch (_: Exception) { Toast.makeText(this, "Speech recognition is unavailable", Toast.LENGTH_LONG).show() }
            },
            onSpeak = { text -> tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "access68-answer") },
            onCamera = { cameraLauncher.launch(null) },
            onCaptions = { toggleCaptions() },
            onAction = { runPhoneAction(it) }
        ) } }
    }

    private fun toggleCaptions() {
        if (!android.provider.Settings.canDrawOverlays(this)) {
            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            Toast.makeText(this, "Allow 'Display over other apps', then tap Captions again.", Toast.LENGTH_LONG).show()
            return
        }
        val intent = Intent(this, FloatingCaptionService::class.java).putExtra("text", "Access68 captions are ready")
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
    }

    private fun runPhoneAction(command: String) {
        val lower = command.lowercase(Locale.ROOT)
        when {
            lower.contains("call ") -> {
                val number = command.substringAfter("call ", "").trim()
                if (number.isNotBlank()) startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
            }
            lower.contains("whatsapp ") -> {
                val target = command.substringAfter("whatsapp ", "").trim()
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + target.filter { it.isDigit() }))) }
                catch (_: Exception) { Toast.makeText(this, "WhatsApp could not be opened", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

@Composable
private fun OcrResultScreen(text: String, back: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Camera text recognition", style = MaterialTheme.typography.headlineSmall)
        Text(text)
        Button(onClick = back) { Text("Back to Access68") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Access68Screen(
    onVoice: (((String) -> Unit) -> Unit), onSpeak: (String) -> Unit,
    onCamera: () -> Unit, onCaptions: () -> Unit, onAction: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(OpenRouterClient.FREE_MODELS.first()) }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("Welcome to Access68. Use voice, camera OCR, captions and AI tools.") }
    var busy by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = { TopAppBar(title = { Text("Access68 AI Assistant") }) },
        bottomBar = { NavigationBar { listOf("Assistant", "Math", "Tasks", "Settings").forEachIndexed { i, label ->
            NavigationBarItem(selected = tab == i, onClick = { tab = i }, label = { Text(label) }, icon = {})
        } } }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tab) {
                0, 1 -> {
                    Text(if (tab == 0) "AI Assistant" else "Math & Reasoning Solver", style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onVoice { spoken -> prompt = spoken; onAction(spoken) } }) { Text("Speak") }
                        OutlinedButton(onClick = onCamera) { Text("Camera OCR") }
                        OutlinedButton(onClick = onCaptions) { Text("Floating captions") }
                    }
                    OutlinedTextField(prompt, { prompt = it }, modifier = Modifier.fillMaxWidth(), label = { Text(if (tab == 0) "Ask Access68" else "Enter a math or reasoning problem") }, minLines = 3)
                    Button(enabled = prompt.isNotBlank() && !busy, onClick = {
                        val query = prompt
                        busy = true
                        scope.launch {
                            answer = OpenRouterClient.askAI(apiKey, query,
                                if (tab == 1) "Solve step by step, explain reasoning, and verify the result." else "You are Access68, a concise and helpful assistant.", model)
                            busy = false
                        }
                    }) { Text(if (busy) "Working..." else if (tab == 1) "Solve step by step" else "Ask AI") }
                    OutlinedButton(onClick = { onSpeak(answer) }) { Text("Read answer aloud") }
                    Text(answer)
                    Text("Quick commands: type 'call 9876543210' or 'whatsapp 91XXXXXXXXXX'. The phone/WhatsApp app opens for your confirmation.")
                }
                2 -> {
                    Text("AI Task Management", style = MaterialTheme.typography.titleLarge)
                    var task by remember { mutableStateOf("") }
                    OutlinedTextField(task, { task = it }, label = { Text("Task description") }, modifier = Modifier.fillMaxWidth())
                    Button(enabled = task.isNotBlank() && !busy, onClick = {
                        busy = true
                        scope.launch {
                            answer = OpenRouterClient.askAI(apiKey, "Suggest an owner and explain why. Task: $task. Example team: Aarav (backend), Priya (UI/UX), Rohan (AI).", model = model)
                            busy = false
                        }
                    }) { Text("Suggest assignment") }
                    Text(answer)
                }
                else -> {
                    Text("Settings", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(apiKey, { apiKey = it }, modifier = Modifier.fillMaxWidth(), label = { Text("OpenRouter API key") })
                    Text("Model")
                    OpenRouterClient.FREE_MODELS.forEach { id ->
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            RadioButton(selected = model == id, onClick = { model = id }); Text(id)
                        }
                    }
                    Text("API key stays in memory only and is not saved. Free model availability and rate limits can change.")
                }
            }
        }
    }
}