package com.example.dadukronik.ai

import com.example.dadukronik.engine.AiPayloadValidator
import com.example.dadukronik.engine.FreeActionLocalParser
import com.example.dadukronik.model.AiMode
import com.example.dadukronik.model.AiSettings
import com.example.dadukronik.model.DiceOutcome
import com.example.dadukronik.model.FreeActionPlan
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.NodeDef
import com.example.dadukronik.model.NodeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class HybridAiClient {

    companion object {
        private const val TIMEOUT_MS = 8000
    }

    suspend fun evaluateFreeAction(
        settings: AiSettings,
        state: GameState,
        node: NodeDef,
        userInput: String
    ): FreeActionPlan = withContext(Dispatchers.IO) {
        val inCombat = node.type == NodeType.COMBAT || node.type == NodeType.BOSS
        val isBoss = node.type == NodeType.BOSS

        if (settings.mode == AiMode.OFFLINE) {
            return@withContext FreeActionLocalParser.parse(userInput, inCombat, isBoss)
        }

        val prompt = PromptBuilder.buildFreeActionPrompt(state, node, userInput)
        val rawResponse = try {
            when (settings.mode) {
                AiMode.BYOK_GEMINI -> callGemini(settings.geminiApiKey, settings.geminiModel, prompt)
                AiMode.CUSTOM_PROXY -> callCustomProxy(settings.proxyUrl, settings.proxyBearerToken, prompt)
                AiMode.OFFLINE -> null
            }
        } catch (_: Exception) {
            null
        }

        if (rawResponse.isNullOrBlank()) {
            return@withContext FreeActionLocalParser.parse(userInput, inCombat, isBoss)
        }

        AiPayloadValidator.validateAndClamp(rawResponse, isBoss)
            ?: FreeActionLocalParser.parse(userInput, inCombat, isBoss)
    }

    suspend fun narrateOutcome(
        settings: AiSettings,
        state: GameState,
        outcome: DiceOutcome
    ): String? = withContext(Dispatchers.IO) {
        if (!settings.useAiNarrator || settings.mode == AiMode.OFFLINE) return@withContext null
        val prompt = PromptBuilder.buildNarratorPrompt(state, outcome)
        return@withContext try {
            val raw = when (settings.mode) {
                AiMode.BYOK_GEMINI -> callGemini(settings.geminiApiKey, settings.geminiModel, prompt)
                AiMode.CUSTOM_PROXY -> callCustomProxy(settings.proxyUrl, settings.proxyBearerToken, prompt)
                AiMode.OFFLINE -> null
            }
            raw?.trim()?.replace(Regex("```[a-zA-Z]*"), "")?.replace("```", "")?.take(320)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun testConnection(settings: AiSettings): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        when (settings.mode) {
            AiMode.OFFLINE -> true to "Mode Lokal Offline aktif (0 token, siap dimainkan)."
            AiMode.BYOK_GEMINI -> {
                if (settings.geminiApiKey.isBlank()) {
                    return@withContext false to "API key Gemini belum diisi."
                }
                try {
                    val reply = callGemini(
                        settings.geminiApiKey,
                        settings.geminiModel,
                        "Balas hanya dengan kata: SIAP"
                    )
                    if (!reply.isNullOrBlank()) {
                        true to "Terhubung ke ${settings.geminiModel}! Respon: ${reply.trim().take(24)}"
                    } else {
                        false to "Respon kosong dari Gemini API."
                    }
                } catch (e: Exception) {
                    false to "Gagal konek: ${e.message?.take(80) ?: "kesalahan jaringan"}"
                }
            }
            AiMode.CUSTOM_PROXY -> {
                if (!settings.proxyUrl.startsWith("https://")) {
                    return@withContext false to "URL proxy wajib menggunakan https://."
                }
                try {
                    val reply = callCustomProxy(settings.proxyUrl, settings.proxyBearerToken, "Balas singkat: SIAP")
                    if (!reply.isNullOrBlank()) {
                        true to "Proxy merespon dengan baik."
                    } else {
                        false to "Respon kosong dari proxy."
                    }
                } catch (e: Exception) {
                    false to "Gagal konek proxy: ${e.message?.take(80) ?: "timeout"}"
                }
            }
        }
    }

    private fun callGemini(apiKey: String, model: String, prompt: String): String? {
        if (apiKey.isBlank()) return null
        val safeModel = model.trim().ifBlank { "gemini-2.5-flash" }
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey.trim())
        }
        val body = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.3)
                    put("maxOutputTokens", 220)
                }
            )
        }
        return conn.useHttpResponse(body.toString()) { responseText ->
            val root = JSONObject(responseText)
            root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
        }
    }

    private fun callCustomProxy(proxyUrl: String, bearerToken: String, prompt: String): String? {
        val cleanUrl = proxyUrl.trim()
        if (!cleanUrl.startsWith("https://")) return null
        val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            if (bearerToken.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${bearerToken.trim()}")
            }
        }
        val body = JSONObject().apply {
            put("prompt", prompt)
            put("max_tokens", 220)
        }
        return conn.useHttpResponse(body.toString()) { responseText ->
            val trimmed = responseText.trim()
            if (trimmed.startsWith("{")) {
                val obj = JSONObject(trimmed)
                obj.optString("text").takeIf { it.isNotBlank() }
                    ?: obj.optString("output").takeIf { it.isNotBlank() }
                    ?: obj.optString("result").takeIf { it.isNotBlank() }
                    ?: trimmed
            } else {
                trimmed
            }
        }
    }

    private fun HttpURLConnection.useHttpResponse(body: String, parser: (String) -> String?): String? {
        try {
            OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body)
                writer.flush()
            }
            val code = responseCode
            val stream = if (code in 200..299) inputStream else errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            return parser(text)
        } finally {
            disconnect()
        }
    }
}
