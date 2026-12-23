package top.moneoo.secondavita

data class Ingredient(
    val name: String,
    val quantity: Double,
    val unit: String
) {
    fun scaled(factor: Double): Ingredient =
        copy(quantity = quantity * factor)
}

data class Recipe(
    val id: String,
    val title: String,
    val servings: Int,
    val minutes: Int,
    val tags: List<String>,
    val source: String,
    val ingredients: List<Ingredient>,
    val steps: List<String>,
    val photoPath: String? = null
)
