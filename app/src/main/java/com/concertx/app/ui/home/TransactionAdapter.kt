package com.concertx.app.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.concertx.app.databinding.ItemTransactionBinding
import com.concertx.app.model.TransactionItem
import com.concertx.app.util.ImageResolver

/**
 * RecyclerView adapter for the Transaction Section. Each row shows the
 * concert's poster, title, venue, date and the transaction quantity, plus an
 * EditText and Update/Delete buttons.
 */
class TransactionAdapter(
    private var items: List<TransactionItem>,
    private val onUpdate: (TransactionItem, String) -> Unit,
    private val onDelete: (TransactionItem) -> Unit
) : RecyclerView.Adapter<TransactionAdapter.VH>() {

    inner class VH(val binding: ItemTransactionBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemTransactionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val trx = items[position]
        with(holder.binding) {
            tvTitle.text = trx.title
            tvVenue.text = trx.venue
            tvDate.text = trx.date
            tvQty.text = "Quantity: ${trx.quantity}"
            etQty.setText(trx.quantity.toString())
            etQty.error = null
            ivPoster.setImageResource(
                ImageResolver.posterResId(root.context, trx.image)
            )

            btnUpdate.setOnClickListener {
                onUpdate(trx, etQty.text.toString().trim())
            }
            btnDelete.setOnClickListener { onDelete(trx) }
        }
    }

    override fun getItemCount(): Int = items.size

    fun update(newItems: List<TransactionItem>) {
        items = newItems
        notifyDataSetChanged()
    }
}
