package top.moneoo.secondavita

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.GridLayoutManager
import top.moneoo.secondavita.databinding.ActivityMainBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: RecipeAdapter
    private lateinit var recipeGridLayoutManager: GridLayoutManager
    private val repo by lazy { RecipeRepository(this) }
    private var allRecipes: List<Recipe> = emptyList()
    private var sortMode: String = "recent"
    private var hasAnimatedInitialRecipes = false

    private val sortLabels = mapOf(
        "recent" to R.string.home_sort_recent,
        "az" to R.string.home_sort_az,
        "time" to R.string.home_sort_time
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        sortMode = getSharedPreferences("sort", MODE_PRIVATE).getString("mode", "recent") ?: "recent"
        binding.sectionLabel.text = getString(sortLabels[sortMode] ?: R.string.home_sort_recent)

        binding.dateLabel.text =
            SimpleDateFormat("EEE, MMM d", Locale.ENGLISH).format(Date())

        binding.homeTitle.setOnLongClickListener {
            AppMenuSheet.show(
                this,
                getString(R.string.home_settings_title),
                listOf(
                    getString(R.string.home_option_apps),
                    getString(R.string.home_option_backup),
                    getString(R.string.home_option_appearance)
                )
            ) { which ->
                when (which) {
                    0 -> startActivity(Intent(this, AppDrawerActivity::class.java))
                    1 -> startActivity(Intent(this, BackupActivity::class.java))
                    2 -> showAppearanceDialog()
                }
            }
            true
        }
        binding.sectionLabel.setOnClickListener { chooseSort() }

        adapter = RecipeAdapter(emptyList()) { recipe -> openDetail(recipe) }
        recipeGridLayoutManager = GridLayoutManager(this, 2)
        binding.recipeGrid.layoutManager = recipeGridLayoutManager
        binding.recipeGrid.adapter = adapter
        binding.recipeGrid.itemAnimator = DefaultItemAnimator().apply {
            addDuration = 180
            removeDuration = 140
            moveDuration = 180
            changeDuration = 0
        }
        binding.recipeGrid.addOnLayoutChangeListener { view, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (left != oldLeft || right != oldRight) {
                val widthDp = (view.width / resources.displayMetrics.density).toInt()
                val columns = (widthDp / 180).coerceAtLeast(2)
                if (recipeGridLayoutManager.spanCount != columns) {
                    recipeGridLayoutManager.spanCount = columns
                }
            }
        }

        binding.searchInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = filter(s?.toString().orEmpty())
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        binding.searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val q = binding.searchInput.text.toString().trim()
                if (q.contains(".") && !q.contains(" ")) {
                    val url = if (q.startsWith("http")) q else "https://$q"
                    startActivity(Intent(this, BrowserActivity::class.java).apply {
                        putExtra("url", url)
                    })
                }
                true
            } else false
        }

        binding.micButton.setOnClickListener {
            startActivity(Intent(this, AssistantActivity::class.java))
        }
        binding.networkButton.setOnClickListener {
            startActivity(Intent(this, NetworkSettingsActivity::class.java))
        }
        binding.plusButton.setOnClickListener { showNewRecipeDialog() }

        binding.navOnline.setOnClickListener {
            startActivity(Intent(this, BrowserActivity::class.java))
        }
        binding.navShopping.setOnClickListener {
            startActivity(Intent(this, ShoppingActivity::class.java))
        }
        binding.navMenu.setOnClickListener {
            startActivity(Intent(this, MenuActivity::class.java))
        }
        binding.navAssistant.setOnClickListener {
            startActivity(Intent(this, AssistantActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        repo.reload()
        loadRecipes()
    }

    private fun chooseSort() {
        val modes = arrayOf("recent", "az", "time")
        val labels = modes.map { getString(sortLabels[it] ?: R.string.home_sort_recent) }.toTypedArray()
        AppMenuSheet.show(this, getString(R.string.home_sort_title), labels.toList(), modes.indexOf(sortMode)) { which ->
                sortMode = modes[which]
                getSharedPreferences("sort", MODE_PRIVATE).edit().putString("mode", sortMode).apply()
                binding.sectionLabel.text = getString(sortLabels[sortMode] ?: R.string.home_sort_recent)
                loadRecipes()
            }
    }

    private fun showAppearanceDialog() {
        val modes = intArrayOf(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES
        )
        val currentMode = getSharedPreferences("appearance", MODE_PRIVATE)
            .getInt("mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        val selected = modes.indexOf(currentMode).coerceAtLeast(0)

        AppMenuSheet.show(
            this,
            getString(R.string.home_appearance_title),
            listOf(
                getString(R.string.home_appearance_system),
                getString(R.string.home_appearance_light),
                getString(R.string.home_appearance_dark)
            ),
            selected
        ) { which ->
                val mode = modes[which]
                getSharedPreferences("appearance", MODE_PRIVATE)
                    .edit()
                    .putInt("mode", mode)
                    .apply()
                AppCompatDelegate.setDefaultNightMode(mode)
            }
    }

    private fun loadRecipes() {
        allRecipes = repo.all()
        filter(binding.searchInput.text?.toString().orEmpty())
    }

    private fun filter(query: String) {
        val q = query.trim().lowercase()
        val filtered = if (q.isEmpty()) allRecipes else allRecipes.filter { r ->
            r.title.lowercase().contains(q) ||
            r.tags.any { it.lowercase().contains(q) } ||
            r.ingredients.any { it.name.lowercase().contains(q) }
        }
        val sorted = when (sortMode) {
            "az" -> filtered.sortedBy { it.title.lowercase() }
            "time" -> filtered.sortedBy { it.minutes }
            else -> filtered.sortedByDescending { repo.lastAccess(it.id) }
        }
        adapter.submit(sorted)
        if (!hasAnimatedInitialRecipes && sorted.isNotEmpty()) {
            hasAnimatedInitialRecipes = true
            binding.recipeGrid.scheduleLayoutAnimation()
        }
    }

    private fun openDetail(recipe: Recipe) {
        startActivity(Intent(this, RecipeDetailActivity::class.java).apply {
            putExtra("recipe_id", recipe.id)
        })
    }

    private fun showNewRecipeDialog() {
        startActivity(Intent(this, RecipeEditorActivity::class.java))
    }
}
