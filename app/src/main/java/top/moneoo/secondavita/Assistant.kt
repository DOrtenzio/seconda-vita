package top.moneoo.secondavita

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class Assistant(context: Context) {

    private val appCtx = context.applicationContext
    private val recipeRepo = RecipeRepository(appCtx)
    private val shoppingRepo = ShoppingListRepository(appCtx)
    private val menuRepo = MenuRepository(appCtx)
    private val settings = AssistantSettings(appCtx)

    fun missingFromMenu(): List<Ingredient> {
        val menuIds = menuRepo.get().values.distinct()
        if (menuIds.isEmpty()) return emptyList()
        val needed = mutableMapOf<String, Ingredient>()
        menuIds.forEach { id ->
            recipeRepo.find(id)?.ingredients?.forEach { ing ->
                needed[ing.name.lowercase()] = ing
            }
        }
        val shoppingNames = shoppingRepo.all().map { it.name.lowercase() }
        return needed.filterKeys { it !in shoppingNames }.values.toList()
    }

    suspend fun ask(prompt: String): String {
        if (settings.enabled) {
            val context = buildContext()
            return withContext(Dispatchers.IO) {
                runCatching { LLMClient.chat(settings, prompt, context) }
                    .getOrElse { fallback(prompt) + "\n\n[LLM non raggiungibile, uso fallback locale]" }
            }
        }
        return fallback(prompt)
    }

    private fun buildContext(): String {
        val recipes = recipeRepo.all().take(15)
        val shopping = shoppingRepo.all()
        val menu = menuRepo.get()
        return buildString {
            appendLine("## Recipes in the library")
            recipes.forEach { r ->
                val ing = r.ingredients.joinToString(", ") { it.name }
                appendLine("· ${r.title} — ${r.minutes} min — ${r.servings} servings — ingredients: $ing")
            }
            appendLine()
            appendLine("## Current shopping list")
            if (shopping.isEmpty()) appendLine("(empty)")
            else shopping.forEach { appendLine("· ${it.name} ${it.quantity}") }
            appendLine()
            appendLine("## Weekly meal plan")
            if (menu.isEmpty()) appendLine("(empty)")
            else menu.forEach { (slot, id) ->
                val t = recipeRepo.find(id)?.title ?: id
                appendLine("· $slot → $t")
            }
        }
    }

    private fun fallback(prompt: String): String {
        val lower = prompt.lowercase().trim()

        if (lower.contains("what is missing") || lower.contains("what's missing") || lower.contains("missing")) {
            val missing = missingFromMenu()
            return if (missing.isEmpty()) "Nothing is missing; your shopping list covers the meal plan."
                   else "${missing.size} ingredients are missing: " +
                       missing.joinToString(", ") { it.name }.take(200)
        }

        if ((lower.contains("list") || lower.contains("shopping")) && !lower.contains("add")) {
            val s = shoppingRepo.all()
            return if (s.isEmpty()) "Your shopping list is empty."
                   else "Shopping list (${s.size}): " + s.joinToString(", ") { it.name }.take(200)
        }

        if (lower.contains("meal plan") || lower.contains("menu") || lower.contains("week")) {
            val recipes = recipeRepo.all().take(5)
            return if (recipes.isEmpty()) "There are no recipes in your library."
            else "Suggestions: " + recipes.joinToString(", ") { it.title }
        }

        if (lower.contains("cook") || lower.contains("make") || lower.contains("ingredients") || lower.contains("fridge")) {
            val recipes = recipeRepo.all()
            if (recipes.isEmpty()) return "There are no recipes in your library."
            val candidates = recipes.mapNotNull { recipe ->
                val matched = recipe.ingredients.count { ing ->
                    ing.name.split(" ").filter { it.length >= 3 }.any { w -> lower.contains(w) }
                }
                if (matched > 0) Pair(recipe, matched) else null
            }.sortedByDescending { it.second }.take(3)
            return if (candidates.isEmpty()) "I could not find recipes with those ingredients."
                   else candidates.joinToString(" · ") { "${it.first.title}" } +
                        " (best matches from your library)"
        }

        if (lower.startsWith("add ")) {
            val item = prompt.substringAfter("add ", "").trim()
                .removeSuffix("to my shopping list")
                .removeSuffix("to the shopping list")
                .removeSuffix("to the list")
                .removePrefix("the ").trim()
            if (item.isNotEmpty()) {
                shoppingRepo.add(ShoppingItem(name = item, quantity = "—", isManual = true, done = false))
                return "Added '$item' to your shopping list."
            }
        }

        return "Try: \"What can I cook with eggs and bacon?\", \"suggest a meal plan\", " +
               "\"what is missing?\", \"add salt to my shopping list\", or \"show my list\"."
    }
}
