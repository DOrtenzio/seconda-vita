package top.moneoo.secondavita

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.view.View
import android.widget.TextView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import top.moneoo.secondavita.databinding.ActivityRecipeDetailBinding
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class RecipeDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRecipeDetailBinding
    private lateinit var recipe: Recipe
    private var currentServings = 4
    private val repo by lazy { RecipeRepository(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRecipeDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val id = intent.getStringExtra("recipe_id") ?: ""
        val found = repo.find(id)
        if (found == null) { finish(); return }
        recipe = found
        currentServings = recipe.servings

        repo.updateLastAccess(recipe.id)

        binding.backButton.setOnClickListener { finish() }
        binding.moreButton.setOnClickListener { showMenu() }

        binding.detailTitle.text = recipe.title
        binding.detailMeta.text =
            buildString {
                if (recipe.minutes > 0) append("${recipe.minutes} min · ")
                append(recipe.tags.joinToString(" · ").ifEmpty { "recipe" })
            }

        val photo = recipe.photoPath?.let { PhotoStore.loadForDetailFromPath(it) }
        if (photo != null) {
            binding.detailPhoto.setImageBitmap(photo)
            binding.detailPhoto.visibility = View.VISIBLE
            binding.detailPhotoPlaceholder.visibility = View.GONE
        } else {
            binding.detailMonogram.text = recipe.title.firstOrNull()?.uppercase() ?: "?"
            binding.detailPhotoPlaceholder.visibility = View.VISIBLE
        }

        binding.servMinus.setOnClickListener { updateServings(currentServings - 1) }
        binding.servPlus.setOnClickListener { updateServings(currentServings + 1) }
        binding.startCookingBtn.setOnClickListener {
            startActivity(Intent(this, CookingActivity::class.java).apply {
                putExtra("recipe_id", recipe.id)
                putExtra("servings", currentServings)
            })
        }

        binding.servVal.text = currentServings.toString()
        renderIngredients()
        renderSteps()
    }

    override fun onResume() {
        super.onResume()
        val fresh = repo.find(recipe.id)
        if (fresh != null && fresh.title != recipe.title) {
            recipe = fresh
            binding.detailTitle.text = recipe.title
        }
    }

    private fun updateServings(newVal: Int) {
        currentServings = newVal.coerceIn(1, 20)
        binding.servVal.text = currentServings.toString()
        renderIngredients()
    }

    private fun renderIngredients() {
        val ratio = currentServings.toDouble() / recipe.servings.toDouble()
        binding.ingredientsList.removeAllViews()
        recipe.ingredients.forEachIndexed { index, ing ->
            val v = layoutInflater.inflate(R.layout.item_ingredient, binding.ingredientsList, false)
            v.findViewById<TextView>(R.id.ingName).text = ing.name
            val s = ing.scaled(ratio)
            v.findViewById<TextView>(R.id.ingQty).text =
                if (s.quantity == 0.0) s.unit.ifEmpty { "—" }
                else if (s.quantity == s.quantity.toLong().toDouble()) "${s.quantity.toLong()} ${s.unit}".trim()
                else "%.1f %s".format(s.quantity, s.unit).trim()
            binding.ingredientsList.addView(v)
            if (index < recipe.ingredients.lastIndex) {
                val divider = View(this).apply {
                    setBackgroundResource(R.drawable.divider_dashed)
                }
                val margin = (12 * resources.displayMetrics.density).toInt()
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (1 * resources.displayMetrics.density).toInt().coerceAtLeast(1)
                ).apply {
                    marginStart = margin
                    marginEnd = margin
                }
                binding.ingredientsList.addView(divider, params)
            }
        }
    }

    private fun renderSteps() {
        binding.stepsList.removeAllViews()
        recipe.steps.forEachIndexed { idx, step ->
            val v = layoutInflater.inflate(R.layout.item_step, binding.stepsList, false)
            v.findViewById<TextView>(R.id.stepNum).text = (idx + 1).toString().padStart(2, '0')
            v.findViewById<TextView>(R.id.stepText).text = step
            binding.stepsList.addView(v)
        }
    }

    private fun showMenu() {
        val options = arrayOf(
            getString(R.string.recipe_menu_edit),
            getString(R.string.recipe_menu_share),
            getString(R.string.recipe_menu_print),
            getString(R.string.recipe_menu_delete)
        )
        AppMenuSheet.show(this, recipe.title, options.toList()) { which ->
            when (which) {
                0 -> startActivity(Intent(this, RecipeEditorActivity::class.java).apply {
                    putExtra("recipe_id", recipe.id)
                })
                1 -> shareRecipe()
                2 -> printRecipe()
                3 -> confirmDelete()
            }
        }
    }

    private fun shareRecipe() {
        val md = buildString {
            appendLine("# ${recipe.title}")
            appendLine()
            if (recipe.minutes > 0) appendLine("${recipe.minutes} min · ${recipe.servings} servings")
            appendLine()
            if (recipe.ingredients.isNotEmpty()) {
                appendLine("## Ingredients")
                recipe.ingredients.forEach { ing ->
                    val q = when {
                        ing.quantity == 0.0 -> ing.unit
                        ing.quantity == ing.quantity.toLong().toDouble() -> "${ing.quantity.toLong()} ${ing.unit}".trim()
                        else -> "%.1f %s".format(ing.quantity, ing.unit).trim()
                    }
                    appendLine("- ${ing.name} $q")
                }
                appendLine()
            }
            if (recipe.steps.isNotEmpty()) {
                appendLine("## Steps")
                recipe.steps.forEachIndexed { i, s -> appendLine("${i + 1}. $s") }
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, recipe.title)
            putExtra(Intent.EXTRA_TEXT, md)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.recipe_share_title)))
    }

    private fun printRecipe() {
        val pdfFile = File(File(cacheDir, "print").apply { mkdirs() }, "${recipe.id}.pdf")
        try {
            generatePdf(recipe, pdfFile)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.recipe_pdf_error, e.message), Toast.LENGTH_SHORT).show()
            return
        }
        val printManager = getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttrs: PrintAttributes?, newAttrs: PrintAttributes,
                cancel: CancellationSignal?, cb: LayoutResultCallback, extras: Bundle?
            ) {
                if (cancel?.isCanceled == true) { cb.onLayoutCancelled(); return }
                val info = PrintDocumentInfo.Builder("${recipe.title}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                cb.onLayoutFinished(info, true)
            }
            override fun onWrite(
                pages: Array<out PageRange>?, destination: ParcelFileDescriptor,
                cancel: CancellationSignal?, cb: WriteResultCallback
            ) {
                if (cancel?.isCanceled == true) { cb.onWriteCancelled(); return }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    cb.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    cb.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(recipe.title, adapter, PrintAttributes.Builder().build())
    }

    private fun generatePdf(r: Recipe, out: File) {
        val pdf = PdfDocument()
        try {
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
            var canvas = page.canvas
            var y = 40f

            val paint = android.graphics.Paint().apply {
                color = Color.BLACK
                isAntiAlias = true
                textSize = 12f
            }

            fun newPageIfNeeded(needed: Float) {
                if (y + needed > 800f) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                    canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    y = 40f
                }
            }

            canvas.drawColor(Color.WHITE)
            paint.textSize = 20f
            paint.isFakeBoldText = true
            paint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            newPageIfNeeded(30f)
            canvas.drawText(r.title.take(45), 40f, y, paint)
            y += 28f

            paint.textSize = 10f
            paint.isFakeBoldText = false
            paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            canvas.drawText("${r.minutes} min · ${r.servings} servings", 40f, y, paint)
            y += 24f

            if (r.ingredients.isNotEmpty()) {
                paint.textSize = 12f
                paint.isFakeBoldText = true
                newPageIfNeeded(20f)
                canvas.drawText("Ingredients", 40f, y, paint)
                y += 18f
                paint.textSize = 11f
                paint.isFakeBoldText = false
                for (ing in r.ingredients) {
                    newPageIfNeeded(16f)
                    val q = when {
                        ing.quantity == 0.0 -> ing.unit
                        ing.quantity == ing.quantity.toLong().toDouble() -> "${ing.quantity.toLong()} ${ing.unit}".trim()
                        else -> "%.1f %s".format(ing.quantity, ing.unit).trim()
                    }
                    canvas.drawText("• ${ing.name} $q".take(85), 40f, y, paint)
                    y += 16f
                }
                y += 10f
            }

            if (r.steps.isNotEmpty()) {
                paint.textSize = 12f
                paint.isFakeBoldText = true
                newPageIfNeeded(20f)
                canvas.drawText("Steps", 40f, y, paint)
                y += 18f
                paint.textSize = 11f
                paint.isFakeBoldText = false
                r.steps.forEachIndexed { idx, step ->
                    newPageIfNeeded(16f)
                    canvas.drawText("${idx + 1}. ${step.take(80)}", 40f, y, paint)
                    y += 16f
                }
            }

            pdf.finishPage(page)
            pdf.writeTo(FileOutputStream(out))
        } finally {
            pdf.close()
        }
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle(R.string.recipe_delete_title)
            .setMessage(R.string.recipe_delete_message)
            .setPositiveButton(R.string.recipe_menu_delete) { _, _ ->
                repo.delete(recipe.id)
                Toast.makeText(this, R.string.recipe_deleted, Toast.LENGTH_SHORT).show()
                finish()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }
}
