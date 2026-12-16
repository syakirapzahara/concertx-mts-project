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
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions

/**
 * Concert Detail Page.
 * Shows full concert details, a Google Map with a marker at the venue's
 * latitude/longitude, and a buy form. The Buy button starts disabled and is
 * enabled only when a valid quantity is entered; buying validates stock,
 * inserts the transaction, decrements stock, and shows a success Toast.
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
        binding.ivPoster.setImageResource(ImageResolver.posterResId(this, c.image))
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
            supportFragmentManager.findFragmentById(R.id.mapFragment) as SupportMapFragment
        mapFragment.getMapAsync(this)
    }

    override fun onMapReady(map: com.google.android.gms.maps.GoogleMap) {
        val c = concert ?: return
        val pos = LatLng(c.latitude, c.longitude)
        // Put the marker on the specified location and name it after the venue.
        map.addMarker(MarkerOptions().position(pos).title(c.venue))
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(pos, 15f))
    }

    private fun setupBuyForm() {
        // The Buy button is enabled only once a valid quantity (> 0) is typed.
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
        val c = concert ?: return
        val qtyText = binding.etQuantity.text.toString().trim()

        // Validation: quantity filled.
        if (qtyText.isEmpty()) {
            toast("Quantity must be filled")
            return
        }
        // Validation: quantity is a number greater than 0.
        val qty = qtyText.toIntOrNull()
        if (qty == null || qty <= 0) {
            toast("Quantity must be a number greater than 0")
            return
        }
        // Validation: quantity does not exceed available stock.
        if (qty > c.stock) {
            toast("Only ${c.stock} tickets left in stock")
            return
        }

        // Insert transaction, decrement stock, show success.
        val userId = session.getUserId()
        db.insertTransaction(userId, c.concertId, qty)
        db.decrementStock(c.concertId, qty)

        // Refresh local concert to reflect the new stock.
        concert = db.getConcertById(c.concertId)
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
