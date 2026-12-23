package top.moneoo.secondavita

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import top.moneoo.secondavita.databinding.ActivityAppDrawerBinding

class AppDrawerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAppDrawerBinding
    private lateinit var adapter: AppAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAppDrawerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.backButton.setOnClickListener { finish() }

        adapter = AppAdapter { app -> launchApp(app) }
        val gridLayoutManager = GridLayoutManager(this, 4)
        binding.appGrid.layoutManager = gridLayoutManager
        binding.appGrid.adapter = adapter
        binding.appGrid.addOnLayoutChangeListener { view, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (left != oldLeft || right != oldRight) {
                val widthDp = (view.width / resources.displayMetrics.density).toInt()
                gridLayoutManager.spanCount = (widthDp / 88).coerceIn(4, 8)
            }
        }

        loadApps()
    }

    private fun loadApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map { ri ->
                AppInfo(
                    label = ri.loadLabel(pm).toString(),
                    packageName = ri.activityInfo.packageName,
                    icon = ri.loadIcon(pm)
                )
            }
            .sortedBy { it.label.lowercase() }
        adapter.submit(apps)
    }

    private fun launchApp(app: AppInfo) {
        val intent = packageManager.getLaunchIntentForPackage(app.packageName)
        if (intent != null) startActivity(intent)
        else Toast.makeText(
            this,
            getString(R.string.drawer_open_error, app.label),
            Toast.LENGTH_SHORT
        ).show()
    }
}
