package top.moneoo.secondavita

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.moneoo.secondavita.databinding.ActivityRecipeEditorBinding
import java.io.File

class RecipeEditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRecipeEditorBinding
    private val repo by lazy { RecipeRepository(this) }
    private var recipeId: String = ""
    private var existing: Recipe? = null
    private var photoPath: String? = null

    private val ingredientRows = mutableListOf<Triple<EditText, EditText, EditText>>()
    private val stepRows = mutableListOf<EditText>()

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val id = recipeId.ifEmpty { "recipe-${System.currentTimeMillis()}" }
            recipeId = id
            lifecycleScope.launch {
                val path = withContext(Dispatchers.IO) { repo.savePhoto(id, uri) }
                if (path != null) {
                    photoPath = path
                    val bmp = withContext(Dispatchers.IO) { PhotoStore.loadForDetailFromPath(path) }
                    if (bmp != null) {
                        binding.editorPhoto.setImageBitmap(bmp)
                        binding.editorPhotoHint.visibility = View.GONE
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRecipeEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        recipeId = intent.getStringExtra("recipe_id") ?: ""
        existing = if (recipeId.isNotEmpty()) repo.find(recipeId) else null

        binding.backButton.setOnClickListener { finish() }
        binding.saveButton.setOnClickListener { save() }
        binding.editorPhotoContainer.setOnClickListener {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.addIngredientBtn.setOnClickListener { addIngredientRow() }
        binding.addStepBtn.setOnClickListener { addStepRow() }

        if (existing != null) populate(existing!!)
        else {
            binding.editorTitle.setText("")
            binding.editorServings.setText("2")
            binding.editorMinutes.setText("0")
            binding.editorTags.setText("")
            addIngredientRow()
            addStepRow()
        }
    }

    private fun populate(r: Recipe) {
        binding.editorTitle.setText(r.title)
        binding.editorServings.setText(r.servings.toString())
        binding.editorMinutes.setText(r.minutes.toString())
        binding.editorTags.setText(r.tags.joinToString(", "))
        photoPath = r.photoPath
        if (photoPath != null) {
            val bmp = PhotoStore.loadForDetailFromPath(photoPath!!)
            if (bmp != null) {
                binding.editorPhoto.setImageBitmap(bmp)
                binding.editorPhotoHint.visibility = View.GONE
            }
        }
        r.ingredients.forEach { addIngredientRow(it) }
        r.steps.forEach { addStepRow(it) }
    }

    private fun addIngredientRow(initial: Ingredient? = null) {
        val v = layoutInflater.inflate(R.layout.item_ingredient_edit, binding.ingredientsContainer, false)
        val name = v.findViewById<EditText>(R.id.editIngName)
        val qty = v.findViewById<EditText>(R.id.editIngQty)
        val unit = v.findViewById<EditText>(R.id.editIngUnit)
        if (initial != null) {
            name.setText(initial.name)
            qty.setText(
                if (initial.quantity == 0.0) ""
                else if (initial.quantity == initial.quantity.toLong().toDouble()) initial.quantity.toLong().toString()
                else "%.1f".format(initial.quantity)
            )
            unit.setText(initial.unit)
        }
        val row = Triple(name, qty, unit)
        v.findViewById<ImageButton>(R.id.removeIngBtn).setOnClickListener {
            binding.ingredientsContainer.removeView(v)
            ingredientRows.remove(row)
        }
        binding.ingredientsContainer.addView(v)
        ingredientRows.add(row)
    }

    private fun addStepRow(initial: String? = null) {
        val v = layoutInflater.inflate(R.layout.item_step_edit, binding.stepsContainer, false)
        val edit = v.findViewById<EditText>(R.id.editStepText)
        if (initial != null) edit.setText(initial)
        v.findViewById<ImageButton>(R.id.removeStepBtn).setOnClickListener {
            binding.stepsContainer.removeView(v)
            stepRows.remove(edit)
        }
        binding.stepsContainer.addView(v)
        stepRows.add(edit)
    }

    private fun save() {
        val title = binding.editorTitle.text.toString().trim()
        if (title.isEmpty()) {
            Toast.makeText(this, R.string.editor_title_required, Toast.LENGTH_SHORT).show()
            return
        }
        val id = recipeId.ifEmpty { "recipe-${System.currentTimeMillis()}" }
        val servings = binding.editorServings.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 2
        val minutes = binding.editorMinutes.text.toString().toIntOrNull()?.coerceAtLeast(0) ?: 0
        val tags = binding.editorTags.text.toString().split(",").map { it.trim() }.filter { it.isNotEmpty() }

        val ingredients = ingredientRows.mapNotNull { (n, q, u) ->
            val name = n.text.toString().trim()
            if (name.isEmpty()) return@mapNotNull null
            val qty = q.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
            Ingredient(name, qty, u.text.toString().trim())
        }
        val steps = stepRows.mapNotNull { e ->
            e.text.toString().trim().takeIf { it.isNotEmpty() }
        }

        val recipe = Recipe(
            id = id, title = title, servings = servings, minutes = minutes,
            tags = tags, source = existing?.source ?: "manual",
            ingredients = ingredients, steps = steps, photoPath = photoPath
        )
        repo.save(recipe)
        Toast.makeText(this, R.string.editor_saved, Toast.LENGTH_SHORT).show()
        finish()
    }
}