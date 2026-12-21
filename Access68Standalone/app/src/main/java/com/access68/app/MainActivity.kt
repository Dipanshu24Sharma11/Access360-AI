package com.access68.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Access68Screen() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Access68Screen() {
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(OpenRouterClient.FREE_MODELS.first()) }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("Welcome to Access68. Add an OpenRouter key to try AI chat.") }
    var busy by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Access68 AI Assistant") }) },
        bottomBar = {
            NavigationBar {
                listOf("Assistant", "Math", "Tasks", "Settings").forEachIndexed { index, label ->
                    NavigationBarItem(selected = tab == index, onClick = { tab = index }, label = { Text(label) }, icon = { })
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tab) {
                0, 1 -> {
                    Text(if (tab == 0) "AI Assistant" else "Math & Reasoning Solver", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(prompt, { prompt = it }, modifier = Modifier.fillMaxWidth(), label = { Text(if (tab == 0) "Ask Access68" else "Enter a math or reasoning problem") }, minLines = 3)
                    Button(enabled = prompt.isNotBlank() && !busy, onClick = {
                        busy = true
                        scope.launch {
                            answer = OpenRouterClient.askAI(apiKey, prompt,
                                if (tab == 1) "Solve step by step, explain reasoning, and verify the result." else "You are Access68, a concise and helpful assistant.", model)
                            busy = false
                        }
                    }) { Text(if (busy) "Working..." else if (tab == 1) "Solve step by step" else "Send") }
                    Text(answer)
                }
                2 -> {
                    Text("AI Task Management", style = MaterialTheme.typography.titleLarge)
                    var task by remember { mutableStateOf("") }
                    OutlinedTextField(task, { task = it }, label = { Text("Task description") }, modifier = Modifier.fillMaxWidth())
                    Button(enabled = task.isNotBlank() && !busy, onClick = {
                        busy = true
                        scope.launch {
                            answer = OpenRouterClient.askAI(apiKey, "Suggest an owner and explain why. Task: " + task + ". Example team: Aarav (backend), Priya (UI/UX), Rohan (AI).", model = model)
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
                            RadioButton(selected = model == id, onClick = { model = id })
                            Text(id)
                        }
                    }
                    Text("The API key is held in memory only and is not saved.")
                }
            }
        }
    }
}
