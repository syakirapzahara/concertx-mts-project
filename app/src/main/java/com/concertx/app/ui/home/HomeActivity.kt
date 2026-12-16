package com.concertx.app.ui.home

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.concertx.app.R
import com.concertx.app.data.DatabaseHelper
import com.concertx.app.data.SessionManager
import com.concertx.app.databinding.ActivityHomeBinding
import com.concertx.app.ui.auth.LoginActivity

/**
 * Home Page.
 * Hosts three sections (Home, Transaction, Profile) switched via Bottom
 * Navigation (defined in res/menu/bottom_nav_menu.xml), each implemented as a Fragment.
 */
class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = DatabaseHelper.getInstance(this)
        val session = SessionManager(this)
        if (!session.hasValidSession(db)) {
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
            return
        }

        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) {
            switchTo(HomeFragment())
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_transaction -> TransactionFragment()
                R.id.nav_profile -> ProfileFragment()
                else -> HomeFragment()
            }
            switchTo(fragment)
            true
        }
        binding.bottomNav.setOnItemReselectedListener { /* keep current section */ }
    }

    private fun switchTo(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    /** Lets a section programmatically switch to another section. */
    fun selectTab(itemId: Int) {
        binding.bottomNav.selectedItemId = itemId
    }
}
