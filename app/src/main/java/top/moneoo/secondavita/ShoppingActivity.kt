package top.moneoo.secondavita

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import top.moneoo.secondavita.databinding.ActivityShoppingBinding
import top.moneoo.secondavita.databinding.ItemShoppingBinding

class ShoppingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityShoppingBinding
    private lateinit var adapter: ShopAdapter
    private val repo by lazy { ShoppingListRepository(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityShoppingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.backButton.setOnClickListener { finish() }
        binding.addManualBtn.setOnClickListener { showAddDialog() }
        binding.suggestBtn.setOnClickListener { suggestMissing() }

        adapter = ShopAdapter(repo.all(),
            onToggle = { item, checked ->
                val list = repo.all().toMutableList()
                val idx = list.indexOfFirst {
                    it.name.equals(item.name, ignoreCase = true) && it.isManual == item.isManual
                }
                if (idx >= 0) {
                    list[idx] = list[idx].copy(done = checked)
                    repo.save(list)
                }
            },
            onDelete = { item ->
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.shopping_delete_title, item.name))
                    .setPositiveButton(R.string.recipe_menu_delete) { _, _ ->
                        val list = repo.all().filter {
                            !(it.name.equals(item.name, ignoreCase = true) && it.isManual == item.isManual)
                        }
                        repo.save(list)
                        adapter.submit(list)
                    }
                    .setNegativeButton(R.string.action_cancel, null)
                    .show()
            }
        )

        binding.shopList.layoutManager = LinearLayoutManager(this)
        binding.shopList.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        adapter.submit(repo.all())
    }

    private fun showAddDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        val nameField = EditText(this).apply {
            hint = getString(R.string.shopping_name_hint)
            inputType = InputType.TYPE_CLASS_TEXT
            styleDialogField()
        }
        val qtyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 0)
        }
        val qtyField = EditText(this).apply {
            hint = getString(R.string.shopping_quantity_hint)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            styleDialogField()
        }
        val unitField = EditText(this).apply {
            hint = getString(R.string.shopping_unit_hint)
            styleDialogField()
        }
        qtyRow.addView(qtyField, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        qtyRow.addView(unitField, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        container.addView(nameField)
        container.addView(qtyRow)

        AlertDialog.Builder(this)
            .setTitle(R.string.shopping_add_title)
            .setView(container)
            .setPositiveButton(R.string.action_add) { _, _ ->
                val name = nameField.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(this, R.string.shopping_name_required, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val q = qtyField.text.toString().trim().replace(",", ".").toDoubleOrNull()
                val u = unitField.text.toString().trim()
                val qty = if (q == null && u.isEmpty()) "—"
                          else if (q == null) u
                          else repo.formatQuantity(q, u)
                repo.add(ShoppingItem(name = name, quantity = qty, isManual = true, done = false))
                adapter.submit(repo.all())
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun suggestMissing() {
        val missing = Assistant(this).missingFromMenu()
        if (missing.isEmpty()) {
            Toast.makeText(this, R.string.shopping_all_covered, Toast.LENGTH_LONG).show()
            return
        }
        val items = missing.map {
            val qty = if (it.quantity == 0.0) it.unit
                      else repo.formatQuantity(it.quantity, it.unit)
            ShoppingItem(name = it.name, quantity = qty, isManual = false, done = false)
        }
        repo.addAll(items)
        adapter.submit(repo.all())
        Toast.makeText(
            this,
            getString(R.string.shopping_missing_added, items.size),
            Toast.LENGTH_SHORT
        ).show()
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

class ShopAdapter(
    private var items: List<ShoppingItem>,
    private val onToggle: (ShoppingItem, Boolean) -> Unit,
    private val onDelete: (ShoppingItem) -> Unit
) : RecyclerView.Adapter<ShopAdapter.VH>() {

    fun submit(newItems: List<ShoppingItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemShoppingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size

    inner class VH(private val b: ItemShoppingBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: ShoppingItem) {
            b.shopName.text = item.name
            b.shopName.paint.isStrikeThruText = item.done
            b.shopCheck.setOnCheckedChangeListener(null)
            b.shopCheck.isChecked = item.done
            b.shopCheck.setOnCheckedChangeListener { _, checked -> onToggle(item, checked) }
            b.shopTag.text = b.root.context.getString(
                if (item.isManual) R.string.shopping_manual else R.string.shopping_auto
            )
            b.shopQty.text = item.quantity.ifEmpty { "—" }
            b.root.setOnLongClickListener { onDelete(item); true }
        }
    }
}
