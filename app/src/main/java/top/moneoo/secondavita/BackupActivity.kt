package top.moneoo.secondavita

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import top.moneoo.secondavita.databinding.ActivityBackupBinding
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBackupBinding

    private val createDoc = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let { exportTo(it) } }

    private val openDoc = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { importFrom(it) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBackupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.backButton.setOnClickListener { finish() }
        binding.exportBtn.setOnClickListener {
            createDoc.launch("seconda-vita-${System.currentTimeMillis()}.zip")
        }
        binding.importBtn.setOnClickListener {
            openDoc.launch(arrayOf("application/zip", "*/*"))
        }
    }

    private fun exportTo(uri: Uri) {
        try {
            val ricetteDir = File(filesDir, "ricette").apply { mkdirs() }
            val fotoDir = File(filesDir, "foto").apply { mkdirs() }
            var count = 0
            contentResolver.openOutputStream(uri)?.use { out ->
                ZipOutputStream(out).use { zip ->
                    // Ricette (.md)
                    ricetteDir.listFiles { f -> f.extension == "md" }?.forEach { f ->
                        zip.putNextEntry(ZipEntry(f.name))
                        zip.write(f.readBytes())
                        zip.closeEntry()
                        count++
                    }
                    // Foto (.jpg / .jpeg) — entry flat, senza path
                    fotoDir.listFiles { f ->
                        f.isFile && (f.extension.equals("jpg", true) || f.extension.equals("jpeg", true))
                    }?.forEach { f ->
                        zip.putNextEntry(ZipEntry(f.name))
                        zip.write(f.readBytes())
                        zip.closeEntry()
                    }
                }
            }
            showResult(getString(R.string.backup_exported, count))
        } catch (e: Exception) {
            showResult(getString(R.string.backup_export_error, e.message))
        }
    }

    private fun importFrom(uri: Uri) {
        try {
            val ricetteDir = File(filesDir, "ricette").apply { mkdirs() }
            val fotoDir = File(filesDir, "foto").apply { mkdirs() }
            var count = 0
            contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            // Sanitizza: solo il filename, niente path traversal
                            val safeName = File(entry.name).name
                            when {
                                safeName.endsWith(".md", true) -> {
                                    File(ricetteDir, safeName).outputStream().use { zip.copyTo(it) }
                                    count++
                                }
                                safeName.endsWith(".jpg", true) || safeName.endsWith(".jpeg", true) -> {
                                    File(fotoDir, safeName).outputStream().use { zip.copyTo(it) }
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }
            RecipeRepository(this).reload()
            PhotoStore.clearCache()
            showResult(getString(R.string.backup_imported, count))
        } catch (e: Exception) {
            showResult(getString(R.string.backup_import_error, e.message))
        }
    }

    private fun showResult(text: String) {
        binding.resultText.text = text
        binding.resultText.visibility = View.VISIBLE
    }
}