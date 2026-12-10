package com.slickboss.raffledrawswagdeciderapp

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.slickboss.raffledrawswagdeciderapp.databinding.ActivityMainBinding
import com.slickboss.raffledrawswagdeciderapp.helper.ThemeManager
import com.slickboss.raffledrawswagdeciderapp.ui.AboutFragment
import com.slickboss.raffledrawswagdeciderapp.ui.ParticipantDrawFragment
import com.slickboss.raffledrawswagdeciderapp.ui.SwagDrawFragment
import com.slickboss.raffledrawswagdeciderapp.viewmodel.RaffleViewModel

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: RaffleViewModel by viewModels()

    private val participantFragment by lazy { ParticipantDrawFragment() }
    private val swagFragment by lazy { SwagDrawFragment() }
    private val aboutFragment by lazy { AboutFragment() }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applyTheme(this)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)

        setupNavigation()
        setupThemeToggle()

        // Set default landing page to SwagDraw
        if (savedInstanceState == null) {
            switchFragment(participantFragment, "SwagDraw")
        }
    }

    private fun setupThemeToggle() {
        val isDark = ThemeManager.isDarkMode(this)
        binding.btnThemeToggle.setImageResource(if (isDark) R.drawable.ic_theme_sun else R.drawable.ic_theme_moon)

        binding.btnThemeToggle.setOnClickListener {
            val currentDark = ThemeManager.isDarkMode(this)
            ThemeManager.setDarkMode(this, !currentDark)
            recreate()
        }
    }

    private fun setupNavigation() {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_participants -> {
                    switchFragment(participantFragment, "SwagDraw")
                    true
                }
                R.id.nav_swag -> {
                    switchFragment(swagFragment, "SwagDraw")
                    true
                }
                R.id.nav_about -> {
                    switchFragment(aboutFragment, "About SwagLuckyDraw")
                    true
                }
                else -> false
            }
        }
    }

    private fun switchFragment(fragment: Fragment, title: String) {
        binding.tvToolbarTitle.text = title
        supportFragmentManager.beginTransaction()
            .replace(binding.fragmentContainer.id, fragment)
            .commit()
    }
}
