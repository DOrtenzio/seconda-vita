package top.moneoo.secondavita

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import top.moneoo.secondavita.databinding.ActivityMenuBinding

class MenuActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMenuBinding
    private val menuRepo by lazy { MenuRepository(this) }
    private val recipeRepo by lazy { RecipeRepository(this) }
    private val shoppingRepo by lazy { ShoppingListRepository(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.backButton.setOnClickListener { finish() }
        binding.generateShoppingBtn.setOnClickListener { generateShopping() }
        binding.missingBtn.setOnClickListener { showMissing() }

        renderDays()
    }

    override fun onResume() {
        super.onResume()
        renderDays()
    }

    private fun renderDays() {
        binding.daysContainer.removeAllViews()
        val days = listOf(
            "mon" to "Mon", "tue" to "Tue", "wed" to "Wed", "thu" to "Thu",
            "fri" to "Fri", "sat" to "Sat", "sun" to "Sun"
        )
        val menu = menuRepo.get()
        for ((key, label) in days) {
            val v = layoutInflater.inflate(R.layout.item_menu_day, binding.daysContainer, false)
            v.findViewById<TextView>(R.id.menuDayLabel).text = label

            val lunch = v.findViewById<TextView>(R.id.slotLunch)
            val dinner = v.findViewById<TextView>(R.id.slotDinner)
            val lunchId = menu["$key-lunch"] ?: ""
            val dinnerId = menu["$key-dinner"] ?: ""

            lunch.text = recipeRepo.find(lunchId)?.title ?: getString(R.string.menu_lunch)
            dinner.text = recipeRepo.find(dinnerId)?.title ?: getString(R.string.menu_dinner)

            lunch.setOnClickListener {
                val r = recipeRepo.find(lunchId)
                if (r != null) openDetail(r.id) else pickRecipe("$key-lunch")
            }
            lunch.setOnLongClickListener { pickRecipe("$key-lunch"); true }
            dinner.setOnClickListener {
                val r = recipeRepo.find(dinnerId)
                if (r != null) openDetail(r.id) else pickRecipe("$key-dinner")
            }
            dinner.setOnLongClickListener { pickRecipe("$key-dinner"); true }

            binding.daysContainer.addView(v)
        }
    }

    private fun openDetail(id: String) {
        startActivity(Intent(this, RecipeDetailActivity::class.java).apply {
            putExtra("recipe_id", id)
        })
    }

    private fun pickRecipe(slot: String) {
        val recipes = recipeRepo.all()
        if (recipes.isEmpty()) {
            Toast.makeText(this, R.string.menu_no_recipes, Toast.LENGTH_SHORT).show()
            return
        }
        val options = arrayOf(getString(R.string.menu_empty)) + recipes.map { it.title }.toTypedArray()
        AppMenuSheet.show(this, getString(R.string.menu_pick_recipe), options.toList()) { which ->
            if (which == 0) menuRepo.set(slot, "") else menuRepo.set(slot, recipes[which - 1].id)
            renderDays()
        }
    }

    private fun generateShopping() {
        val menu = menuRepo.get()
        if (menu.isEmpty()) {
            Toast.makeText(this, R.string.menu_empty, Toast.LENGTH_SHORT).show()
            return
        }
        val items = mutableListOf<ShoppingItem>()
        menu.values.distinct().forEach { id ->
            recipeRepo.find(id)?.ingredients?.forEach { ing ->
                val q = if (ing.quantity == 0.0) ing.unit
                        else shoppingRepo.formatQuantity(ing.quantity, ing.unit)
                items.add(ShoppingItem(name = ing.name, quantity = q, isManual = false, done = false))
            }
        }
        shoppingRepo.addAll(items)
        Toast.makeText(
            this,
            getString(R.string.shopping_suggest_added, items.size),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun showMissing() {
        val missing = Assistant(this).missingFromMenu()
        if (missing.isEmpty()) {
            Toast.makeText(this, R.string.shopping_all_covered, Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.menu_missing_title, missing.size))
            .setMessage(missing.joinToString("\n") { "• ${it.name}" })
            .setPositiveButton(R.string.menu_missing_add_to_list) { _, _ ->
                val items = missing.map {
                    val q = if (it.quantity == 0.0) it.unit
                            else shoppingRepo.formatQuantity(it.quantity, it.unit)
                    ShoppingItem(name = it.name, quantity = q, isManual = false, done = false)
                }
                shoppingRepo.addAll(items)
                Toast.makeText(
                    this,
                    getString(R.string.menu_missing_added, items.size),
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton(R.string.action_close, null)
            .show()
    }
}
