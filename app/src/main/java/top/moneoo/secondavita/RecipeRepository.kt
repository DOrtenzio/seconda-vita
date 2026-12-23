package top.moneoo.secondavita

import android.content.Context
import android.net.Uri
import java.io.File

class RecipeRepository(private val context: Context) {

    private val dir: File
        get() = File(context.filesDir, "ricette").apply { mkdirs() }

    private val photoDir: File
        get() = File(context.filesDir, "foto").apply { mkdirs() }

    private val accessPrefs
        get() = context.getSharedPreferences("last_access", Context.MODE_PRIVATE)

    private var cache: List<Recipe>? = null

    fun all(): List<Recipe> {
        cache?.let { return it }
        val starterPrefs = context.getSharedPreferences("recipe_starters", Context.MODE_PRIVATE)
        if (!starterPrefs.getBoolean("v1_installed", false)) {
            seedStarterRecipes()
            starterPrefs.edit().putBoolean("v1_installed", true).apply()
        }
        val result = readAll()
        cache = result
        return result
    }

    private fun readAll(): List<Recipe> =
        dir.listFiles { f -> f.extension == "md" }
            ?.mapNotNull { file ->
                runCatching {
                    RecipeParser.parse(file.nameWithoutExtension, file.readText())
                }.getOrNull()?.let(::resolvePhotoPath)
            }
            ?: emptyList()

    private fun resolvePhotoPath(recipe: Recipe): Recipe {
        val savedPhoto = recipe.photoPath
            ?.let(::File)
            ?.takeIf { it.isFile }
        val localPhoto = PhotoStore.photoFile(context, recipe.id)
            .takeIf { it.isFile }
        val path = savedPhoto ?: localPhoto
        return recipe.copy(photoPath = path?.absolutePath)
    }

    fun find(id: String): Recipe? = all().find { it.id == id }

    fun save(recipe: Recipe) {
        File(dir, "${recipe.id}.md").writeText(toMarkdown(recipe))
        cache = null
    }

    fun delete(id: String) {
        File(dir, "$id.md").delete()
        PhotoStore.delete(context, id)
        cache = null
    }

    fun reload() { cache = null }

    fun photoFile(id: String): File = File(photoDir, "$id.jpg")

    fun savePhoto(id: String, uri: Uri): String? = PhotoStore.saveFromUri(context, id, uri)

    fun updateLastAccess(id: String) {
        accessPrefs.edit().putLong(id, System.currentTimeMillis()).apply()
    }

    fun lastAccess(id: String): Long = accessPrefs.getLong(id, 0L)

    private fun toMarkdown(recipe: Recipe): String = buildString {
        appendLine("---")
        appendLine("title: ${recipe.title}")
        appendLine("servings: ${recipe.servings}")
        appendLine("minutes: ${recipe.minutes}")
        appendLine("tags: ${recipe.tags.joinToString(", ")}")
        appendLine("source: ${recipe.source}")
        appendLine("photo: ${recipe.photoPath ?: ""}")
        appendLine("---")
        appendLine()
        appendLine("# ${recipe.title}")
        appendLine()
        appendLine("## Ingredients")
        for (ing in recipe.ingredients) {
            val qty = if (ing.quantity == 0.0) ing.unit else "${formatQty(ing.quantity)} ${ing.unit}".trim()
            appendLine("- ${ing.name} $qty".trim())
        }
        appendLine()
        appendLine("## Steps")
        recipe.steps.forEachIndexed { idx, step -> appendLine("${idx + 1}. $step") }
    }

    private fun formatQty(q: Double): String =
        if (q == q.toLong().toDouble()) q.toLong().toString() else "%.1f".format(q)

    private fun seedStarterRecipes() {
        fun ingredient(name: String, quantity: Double = 0.0, unit: String = "") =
            Ingredient(name, quantity, unit)

        fun recipe(
            id: String,
            title: String,
            servings: Int,
            minutes: Int,
            category: String,
            ingredients: List<Ingredient>,
            steps: List<String>
        ) = Recipe(
            id = id,
            title = title,
            servings = servings,
            minutes = minutes,
            tags = listOf("Italian", category),
            source = "starter",
            ingredients = ingredients,
            steps = steps
        )

        val starters = listOf(
            recipe(
                "carbonara", "Carbonara (Spaghetti alla Carbonara)", 4, 25, "Pasta",
                listOf(
                    ingredient("Spaghetti", 320.0, "g"),
                    ingredient("Guanciale", 150.0, "g"),
                    ingredient("Pecorino Romano", 60.0, "g"),
                    ingredient("Egg yolks", 4.0),
                    ingredient("Black pepper", unit = "to taste")
                ),
                listOf(
                    "Bring a large pot of salted water to a boil.",
                    "Cut the guanciale into strips and render it in a pan until crisp.",
                    "Whisk the egg yolks with grated Pecorino and plenty of black pepper.",
                    "Cook the spaghetti until al dente and reserve a cup of pasta water.",
                    "Toss the hot pasta with the guanciale off the heat, then mix in the egg sauce with a splash of pasta water.",
                    "Serve immediately with extra Pecorino and black pepper."
                )
            ),
            recipe(
                "risotto-limone", "Lemon Risotto (Risotto al Limone)", 4, 35, "Rice",
                listOf(
                    ingredient("Carnaroli rice", 320.0, "g"),
                    ingredient("Vegetable stock", 1.2, "l"),
                    ingredient("Dry white wine", 120.0, "ml"),
                    ingredient("Lemons", 2.0),
                    ingredient("Butter", 50.0, "g"),
                    ingredient("Parmesan", 60.0, "g"),
                    ingredient("Shallot", 1.0)
                ),
                listOf(
                    "Keep the vegetable stock hot in a saucepan.",
                    "Finely chop the shallot and soften it in half the butter.",
                    "Add the rice and toast for two minutes, then pour in the wine.",
                    "Add hot stock one ladle at a time, stirring until the rice is creamy and al dente.",
                    "Stir in lemon zest, lemon juice, the remaining butter, and Parmesan.",
                    "Rest for one minute and serve."
                )
            ),
            recipe(
                "pizza-margherita", "Margherita Pizza", 4, 30, "Pizza",
                listOf(
                    ingredient("Pizza dough", 600.0, "g"),
                    ingredient("Crushed tomatoes", 250.0, "g"),
                    ingredient("Fresh mozzarella", 250.0, "g"),
                    ingredient("Fresh basil", 12.0, "leaves"),
                    ingredient("Olive oil", 2.0, "tbsp"),
                    ingredient("Salt", unit = "to taste")
                ),
                listOf(
                    "Heat the oven and a baking tray or pizza stone to its highest setting.",
                    "Stretch the dough into four thin rounds.",
                    "Season the tomatoes with salt and spread a thin layer over each base.",
                    "Add torn mozzarella and a drizzle of olive oil.",
                    "Bake until the crust is puffed and golden and the cheese is bubbling.",
                    "Finish with fresh basil and serve hot."
                )
            ),
            recipe(
                "lasagna-bolognese", "Bolognese Lasagna (Lasagne alla Bolognese)", 6, 90, "Pasta",
                listOf(
                    ingredient("Lasagna sheets", 250.0, "g"),
                    ingredient("Ground beef", 400.0, "g"),
                    ingredient("Ground pork", 150.0, "g"),
                    ingredient("Passata", 500.0, "ml"),
                    ingredient("Milk", 700.0, "ml"),
                    ingredient("Butter", 60.0, "g"),
                    ingredient("Flour", 60.0, "g"),
                    ingredient("Parmesan", 100.0, "g"),
                    ingredient("Carrot", 1.0),
                    ingredient("Celery stalk", 1.0),
                    ingredient("Onion", 1.0)
                ),
                listOf(
                    "Finely chop the carrot, celery, and onion and cook gently in olive oil.",
                    "Add both meats and brown them, breaking up any lumps.",
                    "Stir in the passata and simmer gently for 45 minutes.",
                    "Make a béchamel by melting butter, stirring in flour, then gradually whisking in milk until thick.",
                    "Layer meat sauce, pasta sheets, béchamel, and Parmesan in a baking dish.",
                    "Repeat the layers and bake at 190°C until bubbling and golden, about 35 minutes.",
                    "Rest for 10 minutes before slicing."
                )
            ),
            recipe(
                "pesto-genovese", "Pesto Genovese with Pasta", 4, 25, "Pasta",
                listOf(
                    ingredient("Basil leaves", 50.0, "g"),
                    ingredient("Pine nuts", 30.0, "g"),
                    ingredient("Parmesan", 50.0, "g"),
                    ingredient("Pecorino", 20.0, "g"),
                    ingredient("Garlic", 1.0, "clove"),
                    ingredient("Extra-virgin olive oil", 100.0, "ml"),
                    ingredient("Trofie or linguine", 350.0, "g")
                ),
                listOf(
                    "Pound the garlic and pine nuts in a mortar.",
                    "Add basil and a pinch of salt, crushing gently until a green paste forms.",
                    "Mix in the grated cheeses, then slowly stir in the olive oil.",
                    "Cook the pasta in salted water until al dente and reserve a little cooking water.",
                    "Toss the pasta with pesto, loosening it with cooking water as needed.",
                    "Serve with extra grated cheese."
                )
            ),
            recipe(
                "cacio-e-pepe", "Cacio e Pepe", 4, 20, "Pasta",
                listOf(
                    ingredient("Spaghetti or tonnarelli", 360.0, "g"),
                    ingredient("Pecorino Romano", 180.0, "g"),
                    ingredient("Black pepper", 2.0, "tsp"),
                    ingredient("Salt", unit = "to taste")
                ),
                listOf(
                    "Toast freshly cracked black pepper in a wide pan.",
                    "Cook the pasta in lightly salted water until just shy of al dente.",
                    "Whisk finely grated Pecorino with a little warm pasta water into a smooth cream.",
                    "Transfer pasta to the pepper pan with a splash of cooking water.",
                    "Remove from the heat and toss in the cheese cream until glossy.",
                    "Serve immediately with extra Pecorino."
                )
            ),
            recipe(
                "amatriciana", "Amatriciana (Bucatini all'Amatriciana)", 4, 35, "Pasta",
                listOf(
                    ingredient("Bucatini", 360.0, "g"),
                    ingredient("Guanciale", 150.0, "g"),
                    ingredient("Peeled tomatoes", 400.0, "g"),
                    ingredient("Pecorino Romano", 70.0, "g"),
                    ingredient("Chili flakes", 0.5, "tsp"),
                    ingredient("Salt", unit = "to taste")
                ),
                listOf(
                    "Cut the guanciale into strips and cook in a pan until its fat renders.",
                    "Add chili flakes and crushed tomatoes, then simmer for 20 minutes.",
                    "Cook the bucatini in salted water until al dente.",
                    "Toss the pasta with the tomato sauce and a little cooking water.",
                    "Finish with grated Pecorino and serve hot."
                )
            ),
            recipe(
                "osso-buco", "Milanese Braised Veal Shanks (Osso Buco)", 4, 120, "Main course",
                listOf(
                    ingredient("Veal shanks", 4.0),
                    ingredient("Dry white wine", 200.0, "ml"),
                    ingredient("Beef stock", 500.0, "ml"),
                    ingredient("Crushed tomatoes", 200.0, "g"),
                    ingredient("Carrot", 1.0),
                    ingredient("Celery stalk", 1.0),
                    ingredient("Onion", 1.0),
                    ingredient("Lemon zest", 1.0, "tsp"),
                    ingredient("Parsley", 2.0, "tbsp")
                ),
                listOf(
                    "Season the veal shanks, dust lightly with flour, and brown them in a heavy pot.",
                    "Remove the meat and soften chopped onion, carrot, and celery in the same pot.",
                    "Pour in the wine and scrape up the browned bits.",
                    "Return the shanks, add tomatoes and stock, cover, and simmer gently for about 90 minutes.",
                    "Mix lemon zest with chopped parsley and garlic for gremolata.",
                    "Serve the tender shanks topped with gremolata."
                )
            ),
            recipe(
                "caprese-salad", "Caprese Salad (Insalata Caprese)", 4, 15, "Salad",
                listOf(
                    ingredient("Ripe tomatoes", 4.0),
                    ingredient("Fresh mozzarella", 300.0, "g"),
                    ingredient("Fresh basil", 12.0, "leaves"),
                    ingredient("Extra-virgin olive oil", 2.0, "tbsp"),
                    ingredient("Sea salt", unit = "to taste"),
                    ingredient("Black pepper", unit = "to taste")
                ),
                listOf(
                    "Slice the tomatoes and mozzarella into even rounds.",
                    "Arrange them in alternating layers on a serving plate.",
                    "Tuck fresh basil leaves between the slices.",
                    "Drizzle with olive oil and season with salt and pepper.",
                    "Serve at room temperature."
                )
            ),
            recipe(
                "minestrone", "Italian Vegetable Minestrone", 6, 55, "Soup",
                listOf(
                    ingredient("Cannellini beans", 250.0, "g"),
                    ingredient("Small pasta", 120.0, "g"),
                    ingredient("Vegetable stock", 1.5, "l"),
                    ingredient("Crushed tomatoes", 250.0, "g"),
                    ingredient("Carrot", 2.0),
                    ingredient("Celery stalk", 2.0),
                    ingredient("Zucchini", 1.0),
                    ingredient("Potato", 1.0),
                    ingredient("Onion", 1.0),
                    ingredient("Parmesan rind", 1.0)
                ),
                listOf(
                    "Chop the onion, carrots, celery, zucchini, and potato into small pieces.",
                    "Soften the onion, carrot, and celery in olive oil in a large pot.",
                    "Add the remaining vegetables, tomatoes, stock, and Parmesan rind.",
                    "Simmer for 30 minutes, then stir in the beans and pasta.",
                    "Cook until the pasta is tender; remove the Parmesan rind.",
                    "Serve with grated Parmesan and crusty bread."
                )
            ),
            recipe(
                "eggplant-parmigiana", "Eggplant Parmigiana (Parmigiana di Melanzane)", 6, 75, "Vegetarian",
                listOf(
                    ingredient("Eggplants", 3.0),
                    ingredient("Passata", 700.0, "ml"),
                    ingredient("Fresh mozzarella", 300.0, "g"),
                    ingredient("Parmesan", 100.0, "g"),
                    ingredient("Fresh basil", 10.0, "leaves"),
                    ingredient("Olive oil", 2.0, "tbsp"),
                    ingredient("Salt", unit = "to taste")
                ),
                listOf(
                    "Slice the eggplants, salt them lightly, and leave for 20 minutes before patting dry.",
                    "Brush with olive oil and grill or bake until tender and lightly browned.",
                    "Simmer the passata with basil and salt for 15 minutes.",
                    "Layer tomato sauce, eggplant, mozzarella, and Parmesan in a baking dish.",
                    "Repeat the layers and finish with sauce and Parmesan.",
                    "Bake at 190°C for 35 minutes and rest before serving."
                )
            ),
            recipe(
                "gnocchi-sorrentina", "Gnocchi alla Sorrentina", 4, 40, "Pasta",
                listOf(
                    ingredient("Potato gnocchi", 800.0, "g"),
                    ingredient("Passata", 500.0, "ml"),
                    ingredient("Fresh mozzarella", 250.0, "g"),
                    ingredient("Parmesan", 60.0, "g"),
                    ingredient("Fresh basil", 10.0, "leaves"),
                    ingredient("Garlic", 1.0, "clove")
                ),
                listOf(
                    "Warm olive oil in a pan and gently brown the garlic clove.",
                    "Add passata, season, and simmer for 20 minutes; remove the garlic and add basil.",
                    "Boil the gnocchi until they float, then drain.",
                    "Toss the gnocchi with the tomato sauce and transfer to an ovenproof dish.",
                    "Top with diced mozzarella and Parmesan.",
                    "Bake until the cheese melts and turns golden."
                )
            ),
            recipe(
                "focaccia-genovese", "Genoese Focaccia (Focaccia Genovese)", 8, 150, "Bread",
                listOf(
                    ingredient("Bread flour", 500.0, "g"),
                    ingredient("Warm water", 350.0, "ml"),
                    ingredient("Instant yeast", 7.0, "g"),
                    ingredient("Extra-virgin olive oil", 60.0, "ml"),
                    ingredient("Fine salt", 10.0, "g"),
                    ingredient("Coarse salt", 1.0, "tsp")
                ),
                listOf(
                    "Mix flour, yeast, warm water, salt, and one tablespoon of olive oil into a soft dough.",
                    "Knead until smooth, cover, and let rise until doubled.",
                    "Oil a baking tray and press the dough evenly into it.",
                    "Cover and rise again for 30 minutes, then dimple the surface with your fingers.",
                    "Drizzle with olive oil and sprinkle with coarse salt.",
                    "Bake at 220°C until golden, about 20 minutes."
                )
            ),
            recipe(
                "arancini", "Sicilian Rice Balls (Arancini)", 6, 75, "Street food",
                listOf(
                    ingredient("Arborio rice", 300.0, "g"),
                    ingredient("Saffron", 1.0, "pinch"),
                    ingredient("Mozzarella", 150.0, "g"),
                    ingredient("Peas", 100.0, "g"),
                    ingredient("Passata", 200.0, "ml"),
                    ingredient("Ground beef", 150.0, "g"),
                    ingredient("Flour", 100.0, "g"),
                    ingredient("Breadcrumbs", 150.0, "g"),
                    ingredient("Eggs", 2.0)
                ),
                listOf(
                    "Cook the rice in salted water with saffron until tender, then spread it out to cool.",
                    "Brown the beef, add passata and peas, and simmer until thick; cool completely.",
                    "Flatten a handful of rice, add a little filling and mozzarella, then shape into a ball.",
                    "Dip each ball in beaten egg, coat in flour and breadcrumbs.",
                    "Fry in hot oil until crisp and deep golden.",
                    "Drain briefly and serve warm."
                )
            ),
            recipe(
                "tiramisu", "Tiramisu", 8, 35, "Dessert",
                listOf(
                    ingredient("Ladyfingers", 300.0, "g"),
                    ingredient("Mascarpone", 500.0, "g"),
                    ingredient("Eggs", 4.0),
                    ingredient("Sugar", 100.0, "g"),
                    ingredient("Espresso coffee", 300.0, "ml"),
                    ingredient("Cocoa powder", 2.0, "tbsp")
                ),
                listOf(
                    "Separate the eggs. Whisk the yolks with sugar until pale and thick.",
                    "Fold the mascarpone into the yolk mixture until smooth.",
                    "Beat the egg whites to soft peaks and gently fold them into the cream.",
                    "Briefly dip each ladyfinger in cooled espresso and arrange a layer in a dish.",
                    "Spread over half the cream and repeat the layers.",
                    "Chill for at least four hours and dust with cocoa before serving."
                )
            ),
            recipe(
                "panna-cotta", "Vanilla Panna Cotta", 6, 25, "Dessert",
                listOf(
                    ingredient("Heavy cream", 600.0, "ml"),
                    ingredient("Milk", 100.0, "ml"),
                    ingredient("Sugar", 80.0, "g"),
                    ingredient("Gelatin sheets", 8.0, "g"),
                    ingredient("Vanilla bean", 1.0),
                    ingredient("Mixed berries", 200.0, "g")
                ),
                listOf(
                    "Soak the gelatin sheets in cold water until soft.",
                    "Warm cream, milk, sugar, and vanilla until steaming but not boiling.",
                    "Remove from the heat, squeeze the gelatin dry, and stir it into the warm cream.",
                    "Pour into small glasses or moulds and refrigerate until set.",
                    "Serve chilled with fresh berries."
                )
            ),
            recipe(
                "bruschetta", "Tomato Bruschetta (Bruschetta al Pomodoro)", 4, 20, "Starter",
                listOf(
                    ingredient("Rustic bread", 8.0, "slices"),
                    ingredient("Ripe tomatoes", 400.0, "g"),
                    ingredient("Garlic", 1.0, "clove"),
                    ingredient("Fresh basil", 8.0, "leaves"),
                    ingredient("Extra-virgin olive oil", 2.0, "tbsp"),
                    ingredient("Salt", unit = "to taste")
                ),
                listOf(
                    "Dice the tomatoes and mix with torn basil, olive oil, and salt.",
                    "Toast the bread on both sides until crisp.",
                    "Rub each warm slice with the cut side of a garlic clove.",
                    "Spoon the tomato mixture over the bread and serve immediately."
                )
            ),
            recipe(
                "pasta-alla-norma", "Pasta alla Norma", 4, 40, "Pasta",
                listOf(
                    ingredient("Pasta", 350.0, "g"),
                    ingredient("Eggplant", 1.0),
                    ingredient("Passata", 500.0, "ml"),
                    ingredient("Ricotta salata", 80.0, "g"),
                    ingredient("Garlic", 1.0, "clove"),
                    ingredient("Fresh basil", 8.0, "leaves")
                ),
                listOf(
                    "Dice the eggplant, season with salt, and leave for 20 minutes; pat dry.",
                    "Fry or roast the eggplant until golden and tender.",
                    "Simmer passata with garlic and olive oil for 20 minutes, then add basil.",
                    "Cook the pasta until al dente and toss with the tomato sauce.",
                    "Top with eggplant and grated ricotta salata."
                )
            ),
            recipe(
                "saltimbocca", "Roman Veal Rolls (Saltimbocca alla Romana)", 4, 30, "Main course",
                listOf(
                    ingredient("Veal cutlets", 8.0),
                    ingredient("Prosciutto", 8.0, "slices"),
                    ingredient("Fresh sage", 8.0, "leaves"),
                    ingredient("Dry white wine", 120.0, "ml"),
                    ingredient("Butter", 40.0, "g"),
                    ingredient("Black pepper", unit = "to taste")
                ),
                listOf(
                    "Place a sage leaf and a slice of prosciutto on each veal cutlet and secure with a toothpick.",
                    "Season lightly with pepper; prosciutto is already salty.",
                    "Melt half the butter in a pan and cook the cutlets prosciutto-side down first.",
                    "Turn and cook briefly until the veal is just done.",
                    "Remove the meat, add wine and remaining butter, and simmer into a glossy sauce.",
                    "Spoon the sauce over the veal and serve hot."
                )
            ),
            recipe(
                "ribollita", "Tuscan Bread and Vegetable Soup (Ribollita)", 6, 80, "Soup",
                listOf(
                    ingredient("Cannellini beans", 400.0, "g"),
                    ingredient("Tuscan kale", 250.0, "g"),
                    ingredient("Stale rustic bread", 300.0, "g"),
                    ingredient("Vegetable stock", 1.2, "l"),
                    ingredient("Crushed tomatoes", 200.0, "g"),
                    ingredient("Carrot", 2.0),
                    ingredient("Celery stalk", 2.0),
                    ingredient("Onion", 1.0),
                    ingredient("Potato", 1.0)
                ),
                listOf(
                    "Soften chopped onion, carrot, and celery in olive oil in a large pot.",
                    "Add diced potato, tomatoes, beans, and stock; simmer for 25 minutes.",
                    "Stir in chopped kale and cook until tender.",
                    "Layer the soup with torn stale bread in an ovenproof pot.",
                    "Reheat gently until the bread thickens the soup.",
                    "Serve with olive oil and freshly ground pepper."
                )
            ),
            recipe(
                "panzanella", "Tuscan Bread Salad (Panzanella)", 4, 25, "Salad",
                listOf(
                    ingredient("Stale rustic bread", 300.0, "g"),
                    ingredient("Ripe tomatoes", 400.0, "g"),
                    ingredient("Cucumber", 1.0),
                    ingredient("Red onion", 1.0),
                    ingredient("Red wine vinegar", 2.0, "tbsp"),
                    ingredient("Extra-virgin olive oil", 3.0, "tbsp"),
                    ingredient("Fresh basil", 10.0, "leaves")
                ),
                listOf(
                    "Tear the bread into chunks and sprinkle lightly with water to soften.",
                    "Slice the tomatoes, cucumber, and red onion.",
                    "Whisk vinegar, olive oil, salt, and pepper into a dressing.",
                    "Toss the bread and vegetables with the dressing and torn basil.",
                    "Let stand for 15 minutes before serving."
                )
            ),
            recipe(
                "polenta-mushrooms", "Soft Polenta with Mushroom Ragù", 4, 50, "Main course",
                listOf(
                    ingredient("Coarse polenta", 250.0, "g"),
                    ingredient("Water", 1.0, "l"),
                    ingredient("Mixed mushrooms", 400.0, "g"),
                    ingredient("Vegetable stock", 200.0, "ml"),
                    ingredient("Butter", 30.0, "g"),
                    ingredient("Parmesan", 50.0, "g"),
                    ingredient("Garlic", 1.0, "clove"),
                    ingredient("Parsley", 2.0, "tbsp")
                ),
                listOf(
                    "Bring salted water to a boil and gradually whisk in the polenta.",
                    "Cook over low heat, stirring often, until creamy and tender.",
                    "Sauté garlic in olive oil, add sliced mushrooms, and cook until browned.",
                    "Pour in stock and simmer until the mushrooms are saucy; stir in parsley.",
                    "Finish the polenta with butter and Parmesan.",
                    "Serve the mushroom ragù over the hot polenta."
                )
            ),
            recipe(
                "tagliatelle-ragu", "Tagliatelle with Bolognese Ragù", 6, 150, "Pasta",
                listOf(
                    ingredient("Tagliatelle", 500.0, "g"),
                    ingredient("Ground beef", 400.0, "g"),
                    ingredient("Pancetta", 100.0, "g"),
                    ingredient("Passata", 300.0, "ml"),
                    ingredient("Milk", 150.0, "ml"),
                    ingredient("Dry white wine", 150.0, "ml"),
                    ingredient("Carrot", 1.0),
                    ingredient("Celery stalk", 1.0),
                    ingredient("Onion", 1.0),
                    ingredient("Parmesan", 60.0, "g")
                ),
                listOf(
                    "Finely chop the carrot, celery, onion, and pancetta.",
                    "Cook the pancetta and vegetables gently in a heavy pot until soft.",
                    "Add the beef and brown it, breaking it up with a spoon.",
                    "Pour in the wine and let it evaporate, then add the passata.",
                    "Simmer very gently for two hours, stirring occasionally; add milk near the end.",
                    "Cook tagliatelle until al dente and toss with the ragù.",
                    "Serve with grated Parmesan."
                )
            ),
            recipe(
                "sicilian-cannoli", "Sicilian Cannoli", 8, 70, "Dessert",
                listOf(
                    ingredient("Ricotta", 500.0, "g"),
                    ingredient("Powdered sugar", 150.0, "g"),
                    ingredient("Cannoli shells", 8.0),
                    ingredient("Dark chocolate chips", 50.0, "g"),
                    ingredient("Orange zest", 1.0, "tsp"),
                    ingredient("Pistachios", 30.0, "g")
                ),
                listOf(
                    "Drain the ricotta in a sieve in the refrigerator until thick.",
                    "Beat the ricotta with powdered sugar until smooth.",
                    "Fold in chocolate chips and orange zest, then chill the filling.",
                    "Fill a piping bag with the ricotta cream.",
                    "Pipe the filling into both ends of each cannolo shell just before serving.",
                    "Dip the ends in chopped pistachios and dust with powdered sugar."
                )
            ),
            recipe(
                "frittata", "Italian Herb Frittata (Frittata alle Erbe)", 4, 25, "Main course",
                listOf(
                    ingredient("Eggs", 8.0),
                    ingredient("Parmesan", 50.0, "g"),
                    ingredient("Fresh parsley", 2.0, "tbsp"),
                    ingredient("Fresh basil", 6.0, "leaves"),
                    ingredient("Milk", 2.0, "tbsp"),
                    ingredient("Olive oil", 1.0, "tbsp"),
                    ingredient("Salt", unit = "to taste"),
                    ingredient("Black pepper", unit = "to taste")
                ),
                listOf(
                    "Whisk the eggs with milk, grated Parmesan, chopped herbs, salt, and pepper.",
                    "Warm olive oil in an oven-safe skillet over medium-low heat.",
                    "Pour in the egg mixture and cook gently until the edges begin to set.",
                    "Finish under a hot grill until the top is just set and lightly golden.",
                    "Rest briefly, slice into wedges, and serve warm or at room temperature."
                )
            )
        )

        starters.forEach { starter ->
            if (!File(dir, "${starter.id}.md").exists()) save(starter)
        }
    }
}
