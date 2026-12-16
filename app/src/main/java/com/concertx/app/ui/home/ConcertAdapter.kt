package com.concertx.app.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.concertx.app.databinding.ItemConcertBinding
import com.concertx.app.model.Concert
import com.concertx.app.util.ImageResolver

/**
 * RecyclerView adapter showing a concert's poster, title, venue, city and date.
 * Reused by both the Home Section and the Search Page.
 */
class ConcertAdapter(
    private var items: List<Concert>,
    private val onClick: (Concert) -> Unit
) : RecyclerView.Adapter<ConcertAdapter.VH>() {

    inner class VH(val binding: ItemConcertBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemConcertBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val concert = items[position]
        with(holder.binding) {
            tvTitle.text = concert.title
            tvVenue.text = concert.venue
            tvCity.text = concert.city
            tvDate.text = concert.date
            ivPoster.setImageResource(
                ImageResolver.posterResId(root.context, concert.image)
            )
            root.setOnClickListener { onClick(concert) }
        }
    }

    override fun getItemCount(): Int = items.size

    fun update(newItems: List<Concert>) {
        items = newItems
        notifyDataSetChanged()
    }
}
