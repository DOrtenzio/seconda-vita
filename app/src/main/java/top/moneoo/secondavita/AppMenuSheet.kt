package top.moneoo.secondavita

import android.content.Context
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import top.moneoo.secondavita.databinding.DialogAppMenuBinding

object AppMenuSheet {

    fun show(
        context: Context,
        title: String,
        options: List<String>,
        selectedIndex: Int? = null,
        onSelected: (Int) -> Unit
    ) {
        val dialog = BottomSheetDialog(context)
        val binding = DialogAppMenuBinding.inflate(LayoutInflater.from(context))
        binding.menuTitle.text = title

        options.forEachIndexed { index, label ->
            val option = TextView(context).apply {
                text = label
                textSize = 15f
                isClickable = true
                isFocusable = true
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(
                    context.resources.getDimensionPixelSize(R.dimen.menu_option_padding),
                    0,
                    context.resources.getDimensionPixelSize(R.dimen.menu_option_padding),
                    0
                )
                minHeight = context.resources.getDimensionPixelSize(R.dimen.menu_option_height)
                setBackgroundResource(
                    if (index == selectedIndex) R.drawable.bg_cta else R.drawable.bg_menu_slot
                )
                setTextColor(
                    context.getColor(
                        if (index == selectedIndex) R.color.surface else R.color.ink
                    )
                )
                setOnClickListener {
                    dialog.dismiss()
                    onSelected(index)
                }
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                if (index > 0) topMargin = context.resources.getDimensionPixelSize(R.dimen.menu_option_gap)
            }
            binding.menuOptions.addView(option, params)
        }

        dialog.setContentView(binding.root)
        dialog.show()
    }
}
