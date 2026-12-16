package com.concertx.app.ui.detail

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.concertx.app.R
import com.concertx.app.data.DatabaseHelper
import com.concertx.app.data.SessionManager
import com.concertx.app.databinding.ActivityConcertDetailBinding
import com.concertx.app.model.Concert
import com.concertx.app.util.Formats
import com.concertx.app.util.ImageResolver
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions

/**
 * Concert Detail Page.
 * Shows full concert details, a Google Map with a marker named after the venue
 * at the concert's latitude/longitude, and a ticket purchase form. The Buy
 * button starts disabled and becomes enabled once a valid quantity is entered;
 * purchasing validates stock, atomically inserts the transaction and decrements
 * stock in SQLite, and shows a Toast confirmation.
 */
class ConcertDetailActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityConcertDetailBinding
    private lateinit var db: DatabaseHelper
    private lateinit var session: SessionManager

    private var concert: Concert? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityConcertDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper.getInstance(this)
        session = SessionManager(this)

        val concertId = intent.getIntExtra(EXTRA_CONCERT_ID, -1)
        concert = db.getConcertById(concertId)
        val c = concert
        if (c == null) {
            Toast.makeText(this, "Concert not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        bind(c)
        setupMap()
        setupBuyForm()
    }

    private fun bind(c: Concert) {
        ImageResolver.loadPoster(binding.ivPoster, c.image)
        binding.tvTitle.text = c.title
        binding.tvArtist.text = c.artist
        binding.tvVenueCity.text = "${c.venue}, ${c.city}"
        binding.tvDate.text = c.date
        binding.tvPrice.text = Formats.rupiah(c.price)
        binding.tvStock.text = "Available: ${c.stock} tickets"
        binding.tvDescription.text = c.description
    }

    private fun setupMap() {
        val mapFragment =
            supportFragmentManager.findFragmentById(R.id.mapFragment) as? SupportMapFragment
        mapFragment?.getMapAsync(this)
    }

    override fun onMapReady(map: GoogleMap) {
        val c = concert ?: return
        val pos = LatLng(c.latitude, c.longitude)
        // Put the marker on the venue coordinates and name it after the venue.
        val marker = map.addMarker(
            MarkerOptions()
                .position(pos)
                .title(c.venue)
                .snippet(c.city)
        )
        marker?.showInfoWindow()
        map.uiSettings.isZoomControlsEnabled = true
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(pos, 15f))
    }

    private fun setupBuyForm() {
        // The Buy button starts disabled and becomes enabled once a valid quantity (> 0) is typed.
        binding.btnBuy.isEnabled = false
        binding.btnBuy.alpha = 0.5f

        binding.etQuantity.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val qty = s?.toString()?.trim()?.toIntOrNull()
                val enabled = qty != null && qty > 0
                binding.btnBuy.isEnabled = enabled
                binding.btnBuy.alpha = if (enabled) 1f else 0.5f
            }

            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        binding.btnBuy.setOnClickListener { attemptBuy() }
    }

    private fun attemptBuy() {
        val current = concert ?: return
        val fresh = db.getConcertById(current.concertId) ?: return
        concert = fresh

        val qtyText = binding.etQuantity.text.toString().trim()

        // Validation: quantity must be filled.
        if (qtyText.isEmpty()) {
            toast("Quantity must be filled")
            return
        }
        // Validation: quantity must be a number greater than 0.
        val qty = qtyText.toIntOrNull()
        if (qty == null || qty <= 0) {
            toast("Quantity must be a number greater than 0")
            return
        }
        // Validation: quantity must not exceed available ticket stock.
        if (qty > fresh.stock) {
            toast("Only ${fresh.stock} tickets left in stock")
            return
        }

        val userId = session.getUserId()
        if (userId == -1) {
            toast("Session expired. Please log in again")
            return
        }

        // Atomically insert transaction and decrement concert stock.
        val purchased = db.purchaseTickets(userId, fresh.concertId, qty)
        if (!purchased) {
            toast("Failed to complete purchase. Please check available stock")
            return
        }

        // Refresh UI to reflect the updated stock.
        concert = db.getConcertById(fresh.concertId)
        concert?.let { binding.tvStock.text = "Available: ${it.stock} tickets" }
        binding.etQuantity.text?.clear()

        toast("Purchase successful! $qty ticket(s) booked")
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_CONCERT_ID = "extra_concert_id"
    }
}
