package com.access68.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object OpenRouterClient {
    val FREE_MODELS = listOf("openrouter/free", "google/gemma-3-27b-it:free", "meta-llama/llama-3.3-70b-instruct:free")
    private val client = OkHttpClient.Builder().callTimeout(60, TimeUnit.SECONDS).build()

    suspend fun askAI(apiKey: String, prompt: String, systemPrompt: String = "You are Access68, a helpful AI assistant.", model: String = "openrouter/free"): String =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) return@withContext "Add your OpenRouter API key in Settings first."
            val body = JSONObject().apply {
                put("model", model)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", systemPrompt))
                    put(JSONObject().put("role", "user").put("content", prompt))
                })
            }
            val request = Request.Builder().url("https://openrouter.ai/api/v1/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            try {
                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) return@withContext "AI request failed (" + response.code + "). Check key, model availability, and rate limits."
                    JSONObject(raw).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                        ?: "The AI service returned no answer."
                }
            } catch (e: Exception) {
                "Network error: " + (e.localizedMessage ?: "unknown error")
            }
        }
}
