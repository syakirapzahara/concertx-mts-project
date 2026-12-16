package com.concertx.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.concertx.app.data.ConcertRepository
import com.concertx.app.data.DatabaseHelper
import com.concertx.app.databinding.FragmentHomeBinding
import com.concertx.app.model.Concert
import com.concertx.app.ui.detail.ConcertDetailActivity
import com.concertx.app.ui.search.SearchActivity

/**
 * Home Section.
 * Fetches all concerts from the JSON web service with Volley, caches them in
 * SQLite, and shows them in a RecyclerView. Clicking an item opens the Concert
 * Detail Page; the search icon opens the Search Page.
 */
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var db: DatabaseHelper
    private lateinit var repo: ConcertRepository
    private lateinit var adapter: ConcertAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = DatabaseHelper.getInstance(requireContext())
        repo = ConcertRepository(requireContext())

        adapter = ConcertAdapter(emptyList()) { concert -> openDetail(concert) }
        binding.rvConcerts.layoutManager = LinearLayoutManager(requireContext())
        binding.rvConcerts.adapter = adapter

        binding.ivSearch.setOnClickListener {
            startActivity(Intent(requireContext(), SearchActivity::class.java))
        }

        loadConcerts()
    }

    private fun loadConcerts() {
        // Show cached data immediately if present.
        val cached = db.getAllConcerts()
        if (cached.isNotEmpty()) render(cached)

        binding.progress.visibility = if (cached.isEmpty()) View.VISIBLE else View.GONE

        // Fetch from the web service using Volley and cache in SQLite.
        repo.fetchAndCacheConcerts(
            tag = VOLLEY_TAG,
            onSuccess = { concerts ->
                val b = _binding ?: return@fetchAndCacheConcerts
                if (!isAdded) return@fetchAndCacheConcerts
                b.progress.visibility = View.GONE
                render(concerts)
            },
            onError = { message ->
                val b = _binding ?: return@fetchAndCacheConcerts
                if (!isAdded) return@fetchAndCacheConcerts
                b.progress.visibility = View.GONE
                if (db.getAllConcerts().isEmpty()) {
                    b.tvEmpty.visibility = View.VISIBLE
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    private fun render(concerts: List<Concert>) {
        val b = _binding ?: return
        b.tvEmpty.visibility = if (concerts.isEmpty()) View.VISIBLE else View.GONE
        b.rvConcerts.visibility = if (concerts.isEmpty()) View.GONE else View.VISIBLE
        adapter.update(concerts)
    }

    private fun openDetail(concert: Concert) {
        val intent = Intent(requireContext(), ConcertDetailActivity::class.java)
        intent.putExtra(ConcertDetailActivity.EXTRA_CONCERT_ID, concert.concertId)
        startActivity(intent)
    }

    override fun onResume() {
        super.onResume()
        // Reflect any stock/transaction changes made on the detail page.
        val cached = db.getAllConcerts()
        if (cached.isNotEmpty()) render(cached)
    }

    override fun onDestroyView() {
        repo.cancelRequests(VOLLEY_TAG)
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val VOLLEY_TAG = "home_fragment_concerts"
    }
}
