package top.moneoo.secondavita

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.moneoo.secondavita.databinding.ActivityAssistantBinding

class AssistantActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAssistantBinding
    private val assistant by lazy { Assistant(this) }
    private val settings by lazy { AssistantSettings(this) }
    private val historyRepo by lazy { ChatHistoryRepository(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAssistantBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.backButton.setOnClickListener { finish() }
        binding.settingsButton.setOnClickListener { showSettings() }
        binding.sendBtn.setOnClickListener {
            val text = binding.chatInput.text.toString().trim()
            if (text.isEmpty()) return@setOnClickListener
            addAndPersist(text, isUser = true)
            binding.chatInput.setText("")
            lifecycleScope.launch {
                val reply = withContext(Dispatchers.IO) { assistant.ask(text) }
                addAndPersist(reply, isUser = false)
            }
        }

        val history = historyRepo.all()
        if (history.isEmpty()) {
            addAndPersist(getString(R.string.assistant_welcome), isUser = false)
        } else {
            history.forEach { addBubble(it.text, it.isUser) }
        }
    }

    private fun addAndPersist(text: String, isUser: Boolean) {
        addBubble(text, isUser)
        historyRepo.append(ChatMessage(text, isUser, System.currentTimeMillis()))
    }

    private fun showSettings() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        val keyField = EditText(this).apply {
            hint = getString(R.string.assistant_api_key_hint)
            setText(settings.apiKey)
            styleDialogField()
        }
        val urlField = EditText(this).apply {
            hint = getString(R.string.assistant_endpoint_hint)
            setText(settings.apiUrl)
            styleDialogField()
        }
        val modelField = EditText(this).apply {
            hint = getString(R.string.assistant_model_hint)
            setText(settings.model)
            styleDialogField()
        }
        container.addView(keyField)
        container.addView(urlField)
        container.addView(modelField)

        AlertDialog.Builder(this)
            .setTitle(R.string.assistant_settings_title)
            .setView(container)
            .setPositiveButton(R.string.assistant_save) { _, _ ->
                settings.apiKey = keyField.text.toString().trim()
                settings.apiUrl = urlField.text.toString().trim()
                    .ifEmpty { "https://api.groq.com/openai/v1/chat/completions" }
                settings.model = modelField.text.toString().trim()
                    .ifEmpty { "llama-3.1-8b-instant" }
                Toast.makeText(
                    this,
                    getString(if (settings.enabled) R.string.assistant_enabled else R.string.assistant_fallback),
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNeutralButton(R.string.assistant_clear_chat) { _, _ ->
                historyRepo.clear()
                binding.chatContainer.removeAllViews()
                Toast.makeText(this, R.string.assistant_chat_cleared, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun addBubble(text: String, isUser: Boolean) {
        val v = layoutInflater.inflate(R.layout.item_chat_bubble, binding.chatContainer, false)
        val bubble = v.findViewById<TextView>(R.id.chatBubble)
        bubble.text = text
        if (isUser) {
            bubble.setBackgroundResource(R.drawable.bg_chat_user)
            bubble.setTextColor(getColor(R.color.surface))
            (v.layoutParams as? LinearLayout.LayoutParams)?.gravity = Gravity.END
        } else {
            bubble.setBackgroundResource(R.drawable.bg_chat_bot)
            bubble.setTextColor(getColor(R.color.ink))
            (v.layoutParams as? LinearLayout.LayoutParams)?.gravity = Gravity.START
        }
        binding.chatContainer.addView(v)
        binding.chatScroll.post { binding.chatScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun EditText.styleDialogField() {
        background = getDrawable(R.drawable.bg_pill)
        val horizontal = resources.getDimensionPixelSize(R.dimen.dialog_field_padding_horizontal)
        val vertical = resources.getDimensionPixelSize(R.dimen.dialog_field_padding_vertical)
        setPadding(horizontal, vertical, horizontal, vertical)
        setTextColor(getColor(R.color.ink))
        setHintTextColor(getColor(R.color.ink_3))
    }
}
