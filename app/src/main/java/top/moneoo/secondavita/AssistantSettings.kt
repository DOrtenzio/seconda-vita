package top.moneoo.secondavita

import android.content.Context

class AssistantSettings(context: Context) {
    private val prefs = context.getSharedPreferences("assistant", Context.MODE_PRIVATE)

    var apiKey: String
        get() = prefs.getString("api_key", "") ?: ""
        set(v) = prefs.edit().putString("api_key", v).apply()

    var apiUrl: String
        get() = prefs.getString("api_url", "https://api.groq.com/openai/v1/chat/completions") ?: ""
        set(v) = prefs.edit().putString("api_url", v).apply()

    var model: String
        get() = prefs.getString("model", "llama-3.1-8b-instant") ?: ""
        set(v) = prefs.edit().putString("model", v).apply()

    val enabled: Boolean
        get() = apiKey.isNotBlank()

    val isGroq: Boolean
        get() = apiUrl.contains("groq.com")
}
