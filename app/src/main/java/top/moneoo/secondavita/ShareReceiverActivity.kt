package top.moneoo.secondavita

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class ShareReceiverActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val url = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
            .find(sharedText)
            ?.value
            ?.trimEnd('.', ',', '!', '?', ')', ']', '}', '"', '\'', '»', '…')

        if (!url.isNullOrBlank()) {
            startActivity(Intent(this, BrowserActivity::class.java).apply {
                putExtra("url", url)
                putExtra("auto_fetch", true)
            })
        }
        finish()
    }
}
