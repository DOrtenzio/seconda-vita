package top.moneoo.secondavita

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import kotlin.math.ceil

object JsonLdRecipeParser {

    private val scriptPattern = Regex(
        """<script\b[^>]*\btype\s*=\s*(?:"application/ld\+json"|'application/ld\+json'|application/ld\+json)[^>]*>([\s\S]*?)</script\s*>""",
        RegexOption.IGNORE_CASE
    )
    private val quantityPrefix = Regex(
        """^\s*((?:\d+\s+)?\d+/\d+|\d+(?:[.,]\d+)?)\s+(.+?)\s*$"""
    )
    private val knownUnits = setOf(
        "g", "gr", "gram", "grams", "kg", "mg", "ml", "cl", "dl", "l",
        "cup", "cups", "tbsp", "tsp", "tablespoon", "tablespoons", "teaspoon", "teaspoons",
        "oz", "lb", "lbs", "pinch", "pinches", "clove", "cloves", "can", "cans",
        "bunch", "bunches", "sprig", "sprigs", "slice", "slices", "piece", "pieces",
        "package", "packages", "bottle", "bottles", "cucchiaio", "cucchiai",
        "cucchiaino", "cucchiaini", "spicchio", "spicchi", "fetta", "fette",
        "pizzico", "pizzichi", "bustina", "bustine"
    )

    fun parse(html: String, url: String): Recipe? {
        for (block in scriptPattern.findAll(html)) {
            val root = try {
                JSONTokener(block.groupValues[1]).nextValue()
            } catch (_: JSONException) {
                continue
            }

            val objects = mutableListOf<JSONObject>()
            collectObjects(root, objects)
            for (obj in objects) {
                if (!isRecipeType(obj.opt("@type"))) continue
                val recipe = parseRecipeObject(obj, url) ?: continue
                if (recipe.ingredients.isNotEmpty() || recipe.steps.isNotEmpty()) return recipe
            }
        }
        return null
    }

    private fun collectObjects(value: Any?, objects: MutableList<JSONObject>) {
        when (value) {
            is JSONObject -> {
                objects += value
                val keys = value.keys()
                while (keys.hasNext()) collectObjects(value.opt(keys.next()), objects)
            }
            is JSONArray -> {
                for (index in 0 until value.length()) collectObjects(value.opt(index), objects)
            }
        }
    }

    private fun isRecipeType(value: Any?): Boolean {
        val types = when (value) {
            is JSONArray -> (0 until value.length()).map { value.opt(it) }
            else -> listOf(value)
        }
        return types.any { type ->
            val name = type as? String ?: return@any false
            name.substringAfterLast('/').substringAfterLast('#').equals("Recipe", ignoreCase = true)
        }
    }

    private fun parseRecipeObject(obj: JSONObject, url: String): Recipe? {
        val title = stringValue(obj.opt("name")).orEmpty().ifBlank { "Imported recipe" }
        val servings = parseServings(obj.opt("recipeYield"))
        val minutes = parseDurationMinutes(obj.opt("totalTime"))
            ?: parseDurationMinutes(obj.opt("cookTime"))
            ?: 0
        val ingredients = parseIngredients(
            obj.opt("recipeIngredient") ?: obj.opt("ingredients")
        )
        val steps = mutableListOf<String>().also {
            appendInstructions(obj.opt("recipeInstructions"), it)
        }
        if (ingredients.isEmpty() && steps.isEmpty()) return null

        val tags = linkedSetOf<String>()
        addTags(obj.opt("recipeCategory"), tags)
        addTags(obj.opt("keywords"), tags)
        tags.add("importata")

        return Recipe(
            id = "imported-${System.currentTimeMillis()}",
            title = title,
            servings = servings,
            minutes = minutes,
            tags = tags.toList(),
            source = url,
            ingredients = ingredients,
            steps = steps
        )
    }

    private fun parseServings(value: Any?): Int {
        val text = stringValue(value) ?: return 4
        val number = Regex("""\d+(?:[.,]\d+)?""").find(text)?.value
            ?.replace(',', '.')?.toDoubleOrNull()
            ?: return 4
        return number.toInt().takeIf { it > 0 } ?: 4
    }

    private fun parseDurationMinutes(value: Any?): Int? {
        val duration = stringValue(value)?.trim()?.uppercase() ?: return null
        val match = Regex(
            """^PT(?:(\d+(?:[.,]\d+)?)H)?(?:(\d+(?:[.,]\d+)?)M)?(?:(\d+(?:[.,]\d+)?)S)?$"""
        ).matchEntire(duration) ?: return null
        val hours = match.groups[1]?.value?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        val minutes = match.groups[2]?.value?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        val seconds = match.groups[3]?.value?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        return ceil(hours * 60 + minutes + seconds / 60).toInt()
    }

    private fun parseIngredients(value: Any?): List<Ingredient> {
        val values = when (value) {
            is JSONArray -> (0 until value.length()).map { value.opt(it) }
            is String -> listOf(value)
            else -> emptyList()
        }
        return values.mapNotNull { item ->
            val text = when (item) {
                is String -> item
                is JSONObject -> stringValue(item.opt("text"))
                    ?: stringValue(item.opt("name"))
                else -> null
            }?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            parseIngredient(text)
        }
    }

    private fun parseIngredient(text: String): Ingredient {
        val match = quantityPrefix.matchEntire(text) ?: return RecipeParser.parseIngredient(text)
        val quantity = parseQuantity(match.groupValues[1])
            ?: return RecipeParser.parseIngredient(text)
        val remaining = match.groupValues[2].trim().split(Regex("\\s+")).toMutableList()
        if (remaining.isEmpty()) return RecipeParser.parseIngredient(text)

        val unit = remaining.firstOrNull()
            ?.trim('.', ',')
            ?.lowercase()
            ?.takeIf { it in knownUnits }
            ?.let {
                val value = remaining.removeAt(0).trim('.', ',')
                value
            }.orEmpty()
        while (remaining.firstOrNull()?.lowercase() in setOf("of", "di", "de")) {
            remaining.removeAt(0)
        }
        val name = remaining.joinToString(" ").ifBlank { match.groupValues[2] }
        val normalized = listOf(name, quantity.toString(), unit)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        return RecipeParser.parseIngredient(normalized)
    }

    private fun parseQuantity(value: String): Double? {
        val parts = value.trim().split(Regex("\\s+"))
        fun fraction(text: String): Double? {
            val pieces = text.split('/')
            if (pieces.size != 2) return null
            val numerator = pieces[0].toDoubleOrNull() ?: return null
            val denominator = pieces[1].toDoubleOrNull()?.takeIf { it != 0.0 } ?: return null
            return numerator / denominator
        }
        if (parts.size == 2) {
            val whole = parts[0].toDoubleOrNull()
            val fraction = fraction(parts[1])
            if (whole != null && fraction != null) return whole + fraction
        }
        return fraction(parts.singleOrNull().orEmpty())
            ?: value.replace(',', '.').toDoubleOrNull()
    }

    private fun appendInstructions(value: Any?, steps: MutableList<String>) {
        when (value) {
            is String -> value.trim().takeIf { it.isNotEmpty() }?.let(steps::add)
            is JSONArray -> {
                for (index in 0 until value.length()) {
                    appendInstructions(value.opt(index), steps)
                }
            }
            is JSONObject -> {
                val itemListElement = value.opt("itemListElement")
                if (itemListElement != null) appendInstructions(itemListElement, steps)
                else appendInstructions(value.opt("text"), steps)
            }
        }
    }

    private fun addTags(value: Any?, tags: MutableSet<String>) {
        when (value) {
            is String -> value.split(',').map(String::trim).filter(String::isNotEmpty).forEach(tags::add)
            is JSONArray -> {
                for (index in 0 until value.length()) addTags(value.opt(index), tags)
            }
        }
    }

    private fun stringValue(value: Any?): String? = when (value) {
        is String -> value
        is Number -> value.toString()
        is JSONArray -> (0 until value.length())
            .mapNotNull { stringValue(value.opt(it)) }
            .joinToString(", ")
        JSONObject.NULL, null -> null
        else -> null
    }
}
