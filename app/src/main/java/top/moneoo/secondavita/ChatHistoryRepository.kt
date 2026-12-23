package top.moneoo.secondavita

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val timestamp: Long
)

class ChatHistoryRepository(context: Context) {
    private val prefs = context.getSharedPreferences("chat_history", Context.MODE_PRIVATE)
    private val key = "messages"

    fun all(): List<ChatMessage> {
        val json = prefs.getString(key, "[]") ?: "[]"
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChatMessage(
                    text = o.getString("text"),
                    isUser = o.getBoolean("isUser"),
                    timestamp = o.optLong("timestamp", 0L)
                )
            }
        } catch (e: Exception) { emptyList() }
    }

    fun append(msg: ChatMessage) {
        val list = all().toMutableList()
        list.add(msg)
        val trimmed = if (list.size > 100) list.takeLast(100) else list
        save(trimmed)
    }

    fun clear() {
        prefs.edit().remove(key).apply()
    }

    private fun save(list: List<ChatMessage>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().apply {
                put("text", m.text)
                put("isUser", m.isUser)
                put("timestamp", m.timestamp)
            })
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
