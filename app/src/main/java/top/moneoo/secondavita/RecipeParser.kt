package top.moneoo.secondavita

object RecipeParser {

    private val STEP_RE = Regex("""^\d+[\.\)]\s*(.+)$""")

    fun parse(id: String, content: String): Recipe? {
        val lines = content.lines()
        if (lines.isEmpty()) return null

        var i = 0
        val meta = mutableMapOf<String, String>()
        if (lines[0].trim() == "---") {
            i = 1
            while (i < lines.size && lines[i].trim() != "---") {
                val colon = lines[i].indexOf(':')
                if (colon > 0) {
                    meta[lines[i].substring(0, colon).trim().lowercase()] =
                        lines[i].substring(colon + 1).trim()
                }
                i++
            }
            if (i < lines.size) i++
        }

        val title = meta["title"] ?: extractTitle(lines) ?: id
        val servings = meta["servings"]?.toIntOrNull() ?: 2
        val minutes = meta["minutes"]?.toIntOrNull() ?: 0
        val tags = meta["tags"]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
        val source = meta["source"] ?: ""
        val photoPath = meta["photo"]?.takeIf { it.isNotEmpty() }

        val ingredients = mutableListOf<Ingredient>()
        val steps = mutableListOf<String>()
        var section = ""

        for (j in i until lines.size) {
            val line = lines[j].trim()
            if (line.startsWith("##")) {
                section = line.removePrefix("##").trim().lowercase()
                continue
            }
            when {
                section.contains("ingredient") && line.startsWith("-") -> ingredients.add(parseIngredient(line))
                (section.contains("step") || section.contains("pass")) &&
                    (line.matches(STEP_RE) || line.startsWith("-")) -> {
                    val step = when {
                        line.matches(STEP_RE) -> STEP_RE.find(line)?.groupValues?.get(1)?.trim() ?: ""
                        else -> line.removePrefix("-").trim()
                    }
                    if (step.isNotEmpty()) steps.add(step)
                }
            }
        }

        return Recipe(id, title, servings, minutes, tags, source, ingredients, steps, photoPath)
    }

    private fun extractTitle(lines: List<String>): String? {
        for (line in lines) if (line.startsWith("# ")) return line.removePrefix("# ").trim()
        return null
    }

    fun parseIngredient(line: String): Ingredient {
        val text = line.trim().removePrefix("-").removePrefix("*").trim()
        val tokens = text.split(Regex("\\s+")).toMutableList()
        if (tokens.size >= 3 && tokens.takeLast(2).joinToString(" ").equals("to taste", ignoreCase = true)) {
            val unit = tokens.takeLast(2).joinToString(" ")
            repeat(2) { tokens.removeAt(tokens.lastIndex) }
            return Ingredient(tokens.joinToString(" "), 0.0, unit)
        }
        if (tokens.size >= 2 && tokens.last().lowercase().let { it == "q.b." || it == "q.b" || it == "qb" }) {
            val unit = tokens.removeAt(tokens.size - 1)
            return Ingredient(tokens.joinToString(" "), 0.0, unit)
        }
        for (k in tokens.indices) {
            val n = tokens[k].replace(",", ".").toDoubleOrNull()
            if (n != null) {
                val name = tokens.subList(0, k).joinToString(" ").ifEmpty { text }
                val unit = if (k + 1 < tokens.size) tokens.subList(k + 1, tokens.size).joinToString(" ") else ""
                return Ingredient(name, n, unit)
            }
        }
        return Ingredient(text, 0.0, "")
    }
}
