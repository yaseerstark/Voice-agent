package com.personal.voiceassistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

object GeminiClient {
    private val client = OkHttpClient()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun ask(apiKey: String, reminderTitle: String, userSpeech: String): String =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                return@withContext "Add your Gemini API key in settings for live AI answers."
            }
            val url =
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            val prompt =
                "You are a concise, calm personal voice assistant calling the user about their reminder: " +
                    "'$reminderTitle'. The user just said: '$userSpeech'. Reply in 1-2 short spoken sentences."

            val bodyJson = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    )
                )
            }

            val req = Request.Builder()
                .url(url)
                .post(bodyJson.toString().toRequestBody(jsonType))
                .build()

            try {
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) return@withContext "I could not reach Gemini right now."
                    val parsed = JSONObject(raw)
                    val candidates = parsed.optJSONArray("candidates") ?: return@withContext "No reply."
                    val text = candidates.getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts")
                        .getJSONObject(0)
                        .getString("text")
                    text.trim()
                }
            } catch (_: Exception) {
                "Network error while talking to Gemini."
            }
        }
}
