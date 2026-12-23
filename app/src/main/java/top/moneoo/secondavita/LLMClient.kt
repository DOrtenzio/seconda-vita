package top.moneoo.secondavita

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object LLMClient {

    fun chat(settings: AssistantSettings, prompt: String, context: String): String {
        val conn = (URL(settings.apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer ${settings.apiKey}")
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 30_000
        }

        val payload = JSONObject().apply {
            put("model", settings.model)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt()))
                put(JSONObject().put("role", "user").put("content", "$context\n\n---\n\n$prompt"))
            })
            put("temperature", 0.5)
            put("max_tokens", 300)
        }.toString()

        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

        val code = conn.responseCode
        if (code in 200..299) {
            val body = conn.inputStream.bufferedReader().readText()
            return JSONObject(body)
                .getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content").trim()
        } else {
            val err = conn.errorStream?.bufferedReader()?.readText() ?: "HTTP $code"
            throw RuntimeException("API error: $err")
        }
    }

    private fun systemPrompt(): String {
        val lang = Locale.getDefault().language
        val replyLang = when (lang) {
            "it" -> "Italian"
            "es" -> "Spanish"
            "fr" -> "French"
            "de" -> "German"
            "pt" -> "Portuguese"
            else -> "English"
        }
        return "You are a practical cooking assistant. Reply in $replyLang in no more than four sentences. " +
            "Use only the recipes and shopping list provided in the context. If you do not know, say so."
    }
}