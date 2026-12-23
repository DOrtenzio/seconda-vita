package top.moneoo.secondavita

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ShoppingItem(
    val name: String,
    val quantity: String,
    val isManual: Boolean = false,
    val done: Boolean = false
)

class ShoppingListRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("shopping", Context.MODE_PRIVATE)
    private val QTY_RE = Regex("""^\s*([0-9]+(?:[.,][0-9]+)?)\s*(.*?)\s*$""")

    fun all(): List<ShoppingItem> {
        val json = prefs.getString("items", "[]") ?: "[]"
        val arr = JSONArray(json)
        val list = mutableListOf<ShoppingItem>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(ShoppingItem(
                name = o.getString("name"),
                quantity = o.optString("quantity", ""),
                isManual = o.optBoolean("isManual", false),
                done = o.optBoolean("done", false)
            ))
        }
        return list
    }

    fun save(items: List<ShoppingItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("name", item.name)
                put("quantity", item.quantity)
                put("isManual", item.isManual)
                put("done", item.done)
            })
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }

    fun add(item: ShoppingItem) {
        addAll(listOf(item))
    }

    fun addAll(newItems: List<ShoppingItem>) {
        val current = all().toMutableList()
        newItems.forEach { item ->
            val idx = current.indexOfFirst {
                it.name.equals(item.name, ignoreCase = true) && it.isManual == item.isManual
            }
            if (idx < 0) {
                current.add(item)
            } else {
                current[idx] = mergeQuantity(current[idx], item)
            }
        }
        save(current)
    }

    private fun mergeQuantity(existing: ShoppingItem, incoming: ShoppingItem): ShoppingItem {
        val (q1, u1) = parseQuantity(existing.quantity)
        val (q2, u2) = parseQuantity(incoming.quantity)
        return when {
            u1.equals(u2, ignoreCase = true) && q1 != null && q2 != null ->
                existing.copy(quantity = formatQuantity(q1 + q2, u1))
            q1 == null && q2 != null ->
                existing.copy(quantity = incoming.quantity)
            else -> existing
        }
    }

    fun parseQuantity(s: String): Pair<Double?, String> {
        val t = s.trim()
        if (t.isEmpty()) return null to ""
        val m = QTY_RE.matchEntire(t) ?: return null to t
        val num = m.groupValues[1].replace(",", ".").toDoubleOrNull()
        val unit = m.groupValues[2].trim()
        return num to unit
    }

    fun formatQuantity(value: Double, unit: String): String {
        val numStr = if (value == value.toLong().toDouble()) value.toLong().toString()
                    else "%.1f".format(value).trimEnd('0').trimEnd('.')
        return "$numStr $unit".trim()
    }
}
