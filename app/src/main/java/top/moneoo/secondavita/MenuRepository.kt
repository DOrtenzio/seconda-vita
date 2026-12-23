package top.moneoo.secondavita

import android.content.Context
import org.json.JSONObject

class MenuRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("menu", Context.MODE_PRIVATE)

    fun get(): Map<String, String> {
        val json = prefs.getString("menu", "{}") ?: "{}"
        val obj = JSONObject(json)
        val map = mutableMapOf<String, String>()
        for (key in obj.keys()) map[key] = obj.getString(key)
        return map
    }

    fun set(slot: String, recipeId: String) {
        val map = get().toMutableMap()
        if (recipeId.isEmpty()) map.remove(slot) else map[slot] = recipeId
        save(map)
    }

    private fun save(map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("menu", obj.toString()).apply()
    }
}
