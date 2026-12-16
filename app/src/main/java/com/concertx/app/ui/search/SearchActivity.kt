package com.concertx.app.ui.search

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.concertx.app.data.DatabaseHelper
import com.concertx.app.databinding.ActivitySearchBinding
import com.concertx.app.model.Concert
import com.concertx.app.ui.detail.ConcertDetailActivity
import com.concertx.app.ui.home.ConcertAdapter

/**
 * Search Page.
 * Filters the locally cached concert data (SQLite) by title, artist, or city as
 * the user types (case-insensitive, partial match) without re-fetching the API.
 * Reuses the Home Section's concert item layout/adapter and shows "No concerts found"
 * when nothing matches.
 */
class SearchActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySearchBinding
    private lateinit var db: DatabaseHelper
    private lateinit var adapter: ConcertAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySearchBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper.getInstance(this)

        adapter = ConcertAdapter(db.getAllConcerts()) { concert -> openDetail(concert) }
        binding.rvResults.layoutManager = LinearLayoutManager(this)
        binding.rvResults.adapter = adapter

        updateEmptyState(adapter.itemCount)

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                filter(s?.toString()?.trim().orEmpty())
            }

            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        binding.etSearch.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        filter(binding.etSearch.text?.toString()?.trim().orEmpty())
    }

    private fun filter(keyword: String) {
        val results = if (keyword.isEmpty()) {
            db.getAllConcerts()
        } else {
            db.searchConcerts(keyword)
        }
        adapter.update(results)
        updateEmptyState(results.size)
    }

    private fun updateEmptyState(count: Int) {
        val isEmpty = count == 0
        binding.tvEmpty.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.rvResults.visibility = if (isEmpty) View.GONE else View.VISIBLE
    }

    private fun openDetail(concert: Concert) {
        val intent = Intent(this, ConcertDetailActivity::class.java)
        intent.putExtra(ConcertDetailActivity.EXTRA_CONCERT_ID, concert.concertId)
        startActivity(intent)
    }
}
