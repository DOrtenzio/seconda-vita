package top.moneoo.secondavita

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import top.moneoo.secondavita.databinding.ActivityCookingBinding
import java.util.Locale

class CookingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCookingBinding
    private lateinit var recipe: Recipe
    private var stepIdx = 0
    private var currentServings = 2
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()?.lowercase() ?: return@registerForActivityResult
            handleVoiceCommand(text)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCookingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val id = intent.getStringExtra("recipe_id") ?: ""
        val found = RecipeRepository(this).find(id)
        if (found == null) { finish(); return }
        recipe = found
        currentServings = intent.getIntExtra("servings", recipe.servings).coerceAtLeast(1)

        binding.backButton.setOnClickListener { finish() }
        binding.cookTitle.text = recipe.title
        binding.cookServings.text = getString(R.string.cook_servings, currentServings)
        binding.prevBtn.setOnClickListener { goPrev() }
        binding.micBtn.setOnClickListener { startVoice() }
        binding.readBtn.setOnClickListener { speakCurrent() }
        binding.nextBtn.setOnClickListener { goNext() }

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.ENGLISH
                ttsReady = true
                speakCurrent()
            }
        }

        render()
    }

    private fun goPrev() {
        if (stepIdx > 0) {
            stepIdx--
            render()
            speakCurrent()
        }
    }

    private fun goNext() {
        if (stepIdx < recipe.steps.size - 1) {
            stepIdx++
            render()
            speakCurrent()
        } else {
            Toast.makeText(this, R.string.cook_completed, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun startVoice() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.ENGLISH.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.cook_voice_prompt))
        }
        if (intent.resolveActivity(packageManager) == null) {
            Toast.makeText(this, R.string.cook_voice_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        runCatching { voiceLauncher.launch(intent) }
            .onFailure {
                Toast.makeText(this, R.string.cook_voice_unavailable, Toast.LENGTH_SHORT).show()
            }
    }

    private fun handleVoiceCommand(text: String) {
        when {
            text.contains("next") -> goNext()
            text.contains("previous") || text.contains("back") -> goPrev()
            text.contains("repeat") || text.contains("read") -> speakCurrent()
            text.contains("done") || text.contains("finish") || text.contains("close") -> finish()
            else -> Toast.makeText(
                this,
                getString(R.string.cook_voice_not_understood, text),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun render() {
        binding.stepNum.text = (stepIdx + 1).toString().padStart(2, '0')
        binding.stepText.text = recipe.steps[stepIdx]
        binding.cookingScroll.scrollTo(0, 0)
        binding.progress.text = getString(R.string.cook_step_counter, stepIdx + 1, recipe.steps.size)
        binding.nextLabel.text = getString(
            if (stepIdx == recipe.steps.size - 1) R.string.cook_done else R.string.cook_next
        )
        renderDots()
    }

    private fun renderDots() {
        binding.progressDots.removeAllViews()
        val sizePx = (6 * resources.displayMetrics.density).toInt()
        val marginPx = (3 * resources.displayMetrics.density).toInt()
        recipe.steps.forEachIndexed { i, _ ->
            val dot = View(this)
            dot.layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
                marginStart = marginPx
                marginEnd = marginPx
            }
            dot.setBackgroundResource(
                if (i <= stepIdx) R.drawable.bg_dot_done else R.drawable.bg_dot_pending
            )
            binding.progressDots.addView(dot)
        }
    }

    private fun speakCurrent() {
        if (!ttsReady) return
        tts?.speak(
            addIngredientQuantities(recipe.steps[stepIdx]),
            TextToSpeech.QUEUE_FLUSH,
            null,
            "step-$stepIdx"
        )
    }

    private fun addIngredientQuantities(step: String): String {
        val servingsRatio = currentServings.toDouble() / recipe.servings.coerceAtLeast(1)
        val quantitiesByName = linkedMapOf<String, String>()

        recipe.ingredients
            .sortedByDescending { it.name.length }
            .forEach { ingredient ->
                val amount = spokenAmount(ingredient, servingsRatio) ?: return@forEach
                val words = ingredient.name.trim().split(Regex("\\s+")).filter { it.length >= 3 }
                (listOf(ingredient.name.trim()) + words.flatMap { word ->
                    if (word.endsWith("s", ignoreCase = true) && word.length > 3) {
                        listOf(word, word.dropLast(1))
                    } else {
                        listOf(word)
                    }
                }).filter { it.isNotBlank() }.forEach { alias ->
                    quantitiesByName.putIfAbsent(alias.lowercase(Locale.ROOT), amount)
                }
            }

        if (quantitiesByName.isEmpty()) return step
        val alternatives = quantitiesByName.keys
            .sortedByDescending { it.length }
            .joinToString("|") { Regex.escape(it) }
        val ingredientPattern = Regex(
            "(?<![\\p{L}\\p{N}])(?:$alternatives)(?![\\p{L}\\p{N}])",
            RegexOption.IGNORE_CASE
        )
        return ingredientPattern.replace(step) { match ->
            "${match.value}, ${quantitiesByName[match.value.lowercase(Locale.ROOT)]}"
        }
    }

    private fun spokenAmount(ingredient: Ingredient, servingsRatio: Double): String? {
        if (ingredient.quantity == 0.0) {
            return ingredient.unit.trim().takeIf { it.isNotEmpty() }?.let {
                if (it.equals("q.b.", ignoreCase = true) || it.equals("q.b", ignoreCase = true)) {
                    getString(R.string.ingredient_to_taste)
                } else {
                    it
                }
            }
        }
        val quantity = ingredient.quantity * servingsRatio
        val formattedQuantity = if (quantity % 1.0 == 0.0) {
            quantity.toLong().toString()
        } else {
            "%.2f".format(Locale.ENGLISH, quantity).trimEnd('0').trimEnd('.')
        }
        val spokenUnit = when (ingredient.unit.trim().lowercase(Locale.ROOT)) {
            "g" -> getString(R.string.unit_grams)
            "kg" -> getString(R.string.unit_kilograms)
            "ml" -> getString(R.string.unit_milliliters)
            "l" -> getString(R.string.unit_liters)
            "tsp" -> getString(R.string.unit_teaspoons)
            "tbsp" -> getString(R.string.unit_tablespoons)
            "oz" -> getString(R.string.unit_ounces)
            "lb", "lbs" -> getString(R.string.unit_pounds)
            else -> ingredient.unit.trim()
        }
        return listOf(formattedQuantity, spokenUnit)
            .filter { it.isNotEmpty() }
            .joinToString(" ")
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
