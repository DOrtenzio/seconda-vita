package top.moneoo.secondavita

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import top.moneoo.secondavita.databinding.ActivityBrowserBinding
import top.moneoo.secondavita.databinding.DialogImportRecipeBinding

class BrowserActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBrowserBinding
    private var currentUrl = "https://www.google.com/search?q=pasta+recipe"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBrowserBinding.inflate(layoutInflater)
        setContentView(binding.root)

        currentUrl = intent.getStringExtra("url") ?: currentUrl

        binding.webView.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    url?.let {
                        currentUrl = it
                        binding.urlInput.setText(it)
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) {
                        Toast.makeText(
                            this@BrowserActivity,
                            getString(R.string.browser_error, error?.description ?: ""),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            webChromeClient = WebChromeClient()
        }

        binding.backButton.setOnClickListener {
            if (binding.webView.canGoBack()) binding.webView.goBack() else finish()
        }

        binding.urlInput.setText(currentUrl)

        binding.goButton.setOnClickListener {
            val raw = binding.urlInput.text.toString().trim()
            if (raw.isEmpty()) {
                Toast.makeText(this, R.string.browser_url_empty, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            currentUrl = if (raw.startsWith("http")) raw else "https://$raw"
            binding.webView.loadUrl(currentUrl)
        }

        binding.urlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                binding.goButton.performClick()
                true
            } else false
        }

        binding.portOfflineButton.setOnClickListener {
            val url = binding.webView.url ?: currentUrl
            fetchAndParse(url)
        }

        if (intent.getBooleanExtra("auto_fetch", false)) {
            fetchAndParse(currentUrl)
        } else {
            binding.webView.loadUrl(currentUrl)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val newUrl = intent.getStringExtra("url") ?: return
        currentUrl = newUrl
        binding.urlInput.setText(newUrl)
        if (intent.getBooleanExtra("auto_fetch", false)) {
            fetchAndParse(newUrl)
        } else {
            binding.webView.loadUrl(newUrl)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (this::binding.isInitialized && binding.webView.canGoBack()) {
            binding.webView.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (this::binding.isInitialized) {
            binding.webView.destroy()
        }
        super.onDestroy()
    }

    private fun fetchAndParse(url: String) {
        Toast.makeText(this, R.string.browser_loading, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            try {
                val recipe = withContext(Dispatchers.IO) {
                    val doc = Jsoup.connect(url)
                        .userAgent("Mozilla/5.0")
                        .timeout(10_000)
                        .get()
                    val parsed = JsonLdRecipeParser.parse(doc.html(), url)
                        ?.takeIf { it.ingredients.isNotEmpty() || it.steps.isNotEmpty() }
                        ?: parseHtmlRecipe(doc.title(), doc.body().text(), url)

                    val settings = AssistantSettings(this@BrowserActivity)
                    if (settings.enabled && (parsed.ingredients.size < 2 || parsed.steps.size < 2)) {
                        try {
                            val text = doc.body().text().take(4000)
                            val prompt = getString(R.string.browser_extract_prompt, text)
                            val response = LLMClient.chat(settings, prompt, "")
                            parseRecipeJson(response, url) ?: parsed
                        } catch (e: Exception) { parsed }
                    } else parsed
                }
                showConfirmSheet(recipe)
            } catch (e: Exception) {
                Toast.makeText(
                    this@BrowserActivity,
                    getString(R.string.browser_error, e.message),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun parseRecipeJson(json: String, url: String): Recipe? {
        val match = Regex("""\{[\s\S]*\}""").find(json) ?: return null
        return try {
            val obj = JSONObject(match.value)
            val title = obj.optString("title", getString(R.string.browser_imported_title))
            val ingredients = obj.optJSONArray("ingredients")?.let { arr ->
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Ingredient(
                        name = o.optString("name", ""),
                        quantity = o.optDouble("quantity", 0.0),
                        unit = o.optString("unit", "")
                    )
                }
            } ?: emptyList()
            val steps = obj.optJSONArray("steps")?.let { arr ->
                (0 until arr.length()).map { i -> arr.getString(i) }
            } ?: emptyList()
            if (ingredients.isEmpty() && steps.isEmpty()) return null
            Recipe(
                id = "imported-${System.currentTimeMillis()}",
                title = title, servings = 4, minutes = 0,
                tags = listOf("imported"), source = url,
                ingredients = ingredients, steps = steps
            )
        } catch (e: Exception) { null }
    }

    private fun showConfirmSheet(recipe: Recipe) {
        val dialog = BottomSheetDialog(this)
        val sheetBinding = DialogImportRecipeBinding.inflate(layoutInflater)

        sheetBinding.importTitle.setText(recipe.title)
        sheetBinding.importIngredients.setText(
            recipe.ingredients.joinToString("\n") { ing ->
                when {
                    ing.quantity == 0.0 -> "${ing.name} ${ing.unit}".trim()
                    ing.quantity == ing.quantity.toLong().toDouble() -> "${ing.name} ${ing.quantity.toLong()} ${ing.unit}".trim()
                    else -> "${ing.name} %.1f %s".format(ing.quantity, ing.unit).trim()
                }
            }
        )
        sheetBinding.importSteps.setText(recipe.steps.joinToString("\n"))

        sheetBinding.cancelBtn.setOnClickListener { dialog.dismiss() }
        sheetBinding.saveBtn.setOnClickListener {
            val title = sheetBinding.importTitle.text.toString().trim().ifEmpty { recipe.title }
            val ingredients = sheetBinding.importIngredients.text.toString().lines()
                .map { it.trim() }.filter { it.isNotEmpty() }
                .map { RecipeParser.parseIngredient(it) }
            val steps = sheetBinding.importSteps.text.toString().lines()
                .map { it.trim() }.filter { it.isNotEmpty() }

            val id = "imported-${System.currentTimeMillis()}"
            val newRecipe = Recipe(
                id = id, title = title, servings = recipe.servings, minutes = recipe.minutes,
                tags = recipe.tags, source = currentUrl,
                ingredients = ingredients, steps = steps
            )
            RecipeRepository(this@BrowserActivity).save(newRecipe)
            Toast.makeText(this@BrowserActivity, R.string.browser_saved, Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            startActivity(Intent(this@BrowserActivity, RecipeDetailActivity::class.java).apply {
                putExtra("recipe_id", id)
            })
        }

        dialog.setContentView(sheetBinding.root)

        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true

        dialog.show()
    }

    private fun parseHtmlRecipe(title: String, text: String, url: String): Recipe {
        val lower = text.lowercase()
        val ingIdx = listOf(lower.indexOf("ingredients"), lower.indexOf("ingredienti"))
            .filter { it >= 0 }
            .minOrNull() ?: -1
        val prepIdx = listOf(
            lower.indexOf("preparation"),
            lower.indexOf("instructions"),
            lower.indexOf("method"),
            lower.indexOf("preparazione"),
            lower.indexOf("procedimento"),
            lower.indexOf("passaggi")
        ).filter { it > 0 }.minOrNull() ?: -1

        val ingredients = mutableListOf<Ingredient>()
        if (ingIdx >= 0) {
            val end = if (prepIdx > ingIdx) prepIdx else (ingIdx + 500).coerceAtMost(text.length)
            text.substring(ingIdx, end).take(500).split(",", "·", "\n").forEach { part ->
                val t = part.trim()
                if (t.length in 3..40) ingredients.add(Ingredient(t, 0.0, "q.b."))
            }
        }

        val steps = mutableListOf<String>()
        if (prepIdx > 0) {
            text.substring(prepIdx).take(1500)
                .split(Regex("(?<=[.!?])\\s+")).forEach { part ->
                    val t = part.trim()
                    if (t.length in 20..300) steps.add(t)
                }
        }
        if (steps.isEmpty()) steps.add(getString(R.string.browser_open_original, url))

        return Recipe(
            id = "imported", title = title.ifEmpty { getString(R.string.browser_imported_title) },
            servings = 4, minutes = 0, tags = listOf("imported"), source = url,
            ingredients = ingredients, steps = steps.take(15)
        )
    }
}