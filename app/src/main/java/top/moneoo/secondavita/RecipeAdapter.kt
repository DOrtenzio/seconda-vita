package top.moneoo.secondavita

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import top.moneoo.secondavita.databinding.ItemRecipeBinding

class RecipeAdapter(
    private var items: List<Recipe>,
    private val onClick: (Recipe) -> Unit
) : RecyclerView.Adapter<RecipeAdapter.ViewHolder>() {

    fun submit(newItems: List<Recipe>) {
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = items.size
            override fun getNewListSize() = newItems.size

            override fun areItemsTheSame(oldPosition: Int, newPosition: Int) =
                items[oldPosition].id == newItems[newPosition].id

            override fun areContentsTheSame(oldPosition: Int, newPosition: Int) =
                items[oldPosition] == newItems[newPosition]
        })
        items = newItems
        diff.dispatchUpdatesTo(this)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemRecipeBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position], position)
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(
        private val binding: ItemRecipeBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(recipe: Recipe, position: Int) {
            val ctx = binding.root.context
            val isDark = position % 2 == 0
            binding.recipeThumb.setBackgroundResource(
                if (isDark) R.drawable.selector_card_dark else R.drawable.selector_card
            )

            val thumb = recipe.photoPath?.let { PhotoStore.thumbnailFromPath(it) }
            if (thumb != null) {
                binding.recipePhoto.setImageBitmap(thumb)
                binding.recipePhoto.visibility = View.VISIBLE
                binding.recipeNum.visibility = View.GONE
            } else {
                binding.recipePhoto.visibility = View.GONE
                binding.recipeNum.visibility = View.VISIBLE
                binding.recipeNum.text = recipe.title.firstOrNull()?.uppercase() ?: "?"
                binding.recipeNum.setBackgroundResource(
                    if (isDark) R.drawable.bg_monogram_on_dark else R.drawable.bg_monogram_on_light
                )
                binding.recipeNum.setTextColor(
                    if (isDark) ctx.getColor(R.color.surface) else ctx.getColor(R.color.ink)
                )
            }

            binding.recipeTitle.text = recipe.title
            val meta = buildString {
                if (recipe.minutes > 0) append("${recipe.minutes} min · ")
                append("${recipe.servings} servings")
            }
            binding.recipeMeta.text = meta

            binding.root.setOnClickListener { onClick(recipe) }
        }
    }
}
