package com.example.live

import com.example.data.GeminiModelResolver
import com.example.data.db.ChatMessageEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class TextChatResult {
    data class Success(val replyText: String) : TextChatResult()
    data class Error(val messageBn: String) : TextChatResult()
}

/**
 * Sends in-character WhatsApp/imo-style text messages for the selected girl profile
 * using the exact same SystemInstructionBuilder & conversation history so text chat
 * and live voice/video calls share seamless memory & continuity.
 */
class TextChatService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(28, TimeUnit.SECONDS)
        .build()
) {

    fun sendMessage(
        apiKey: String,
        systemInstruction: String,
        recentHistory: List<ChatMessageEntity>,
        userMessage: String
    ): TextChatResult {
        if (apiKey.isBlank()) {
            return TextChatResult.Error("প্রথমে যাচাইকৃত Gemini API কী যোগ করুন।")
        }

        val contents = JSONArray()
        recentHistory.takeLast(24).forEach { msg ->
            val role = if (msg.sender == ChatMessageEntity.SENDER_USER) "user" else "model"
            val text = if (msg.source == ChatMessageEntity.SOURCE_CALL) {
                "[আগের সরাসরি কথার সারাংশ]: ${msg.text}"
            } else {
                msg.text
            }
            contents.put(
                JSONObject().apply {
                    put("role", role)
                    put("parts", JSONArray().put(JSONObject().put("text", text)))
                }
            )
        }

        // Ensure current user message is the final turn if not already appended in recentHistory
        val last = recentHistory.lastOrNull()
        if (last == null || last.sender != ChatMessageEntity.SENDER_USER || last.text != userMessage) {
            contents.put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
                }
            )
        }

        val chatSystemRule = "$systemInstruction\n\n" +
            "=== TEXT CHAT STYLE OVERRIDE ===\n" +
            "- You are replying directly inside a private WhatsApp/imo-style chat with him while feeling right beside him.\n" +
            "- Keep replies natural, vivid, deeply warm, expressive, and conversational in Bangladeshi Bengali (1-4 natural sentences, never robotic lists or markdown/asterisks).\n" +
            "- Continue seamlessly from the previous text or call messages right above."

        val modelsToTry = GeminiModelResolver.fastVideoCandidateModels()
        var lastError = "উত্তর আনতে সমস্যা হয়েছে, আবার চেষ্টা করুন।"

        for (modelId in modelsToTry) {
            val payload = JSONObject().apply {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", chatSystemRule))
                    )
                )
                put("contents", contents)
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", 0.92)
                        put("maxOutputTokens", 360)
                        GeminiModelResolver.fastThinkingLevelFor(modelId)?.let { level ->
                            put("thinkingConfig", JSONObject().put("thinkingLevel", level))
                        }
                    }
                )
            }

            val req = Request.Builder()
                .url(GeminiModelResolver.endpointFor(modelId))
                .addHeader("x-goog-api-key", apiKey.trim())
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            try {
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.code == 404) {
                        val discovered = GeminiModelResolver.discoverActiveFlashModel(httpClient, apiKey)
                        if (discovered != null) {
                            lastError = "মডেল আপডেট হচ্ছে, আবার পাঠান।"
                        }
                        return@use
                    }
                    if (!resp.isSuccessful) {
                        lastError = when (resp.code) {
                            401, 403 -> "API কী সঠিক নয়। সেটিংস থেকে আবার যাচাই করুন।"
                            429 -> "একটু বেশি অনুরোধ হয়েছে, কয়েক সেকেন্ড পর আবার লিখুন।"
                            else -> "সার্ভার ব্যস্ত (${resp.code}), একটু পর চেষ্টা করুন।"
                        }
                        return@use
                    }

                    val parsed = parseReplyText(raw)
                    if (!parsed.isNullOrBlank()) {
                        GeminiModelResolver.markWorking(modelId)
                        return TextChatResult.Success(parsed)
                    }
                }
            } catch (_: Exception) {
                lastError = "ইন্টারনেট সংযোগ দুর্বল, একটু পর আবার লিখুন।"
            }
        }
        return TextChatResult.Error(lastError)
    }

    companion object {
        private val moshi: Moshi = Moshi.Builder().build()
        private val mapAdapter = moshi.adapter<Map<String, Any?>>(
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        )

        fun parseReplyText(rawJson: String): String? {
            return try {
                val root = mapAdapter.fromJson(rawJson) ?: return null
                val candidates = root["candidates"] as? List<*> ?: return null
                val first = candidates.firstOrNull() as? Map<*, *> ?: return null
                val content = first["content"] as? Map<*, *> ?: return null
                val parts = content["parts"] as? List<*> ?: return null
                val text = parts
                    .mapNotNull { (it as? Map<*, *>)?.get("text") as? String }
                    .joinToString("")
                    .trim()
                text.takeIf { it.isNotEmpty() }
            } catch (_: Exception) {
                null
            }
        }
    }
}
