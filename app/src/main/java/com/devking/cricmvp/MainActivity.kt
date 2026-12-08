package com.devking.cricmvp

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import com.devking.cricmvp.databinding.ActivityMainBinding

/**
 * The app's ONLY Activity ("single-Activity architecture"). It owns the app bar and the
 * NavHostFragment; every screen is a Fragment swapped in by the Navigation component.
 * Why: one place for the app bar, shared ViewModels between screens, and simple Back handling.
 */
class MainActivity : AppCompatActivity() {

    // `lateinit`: assigned in onCreate before anything uses it (see CricMvpApp for the explanation).
    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    override fun onCreate(savedInstanceState: Bundle?) {
        /*
         * Edge-to-edge: the app draws behind the status bar and navigation bar.
         * SystemBarStyle.dark(...) = light (white) status-bar icons, because our app bar is navy
         * in both light and dark mode. Must be called before super.onCreate().
         *
         * KOTLIN NOTE - named arguments: `statusBarStyle = ...` names the parameter we're setting.
         * Java has no named arguments; it's especially readable when a function has many parameters.
         */
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        // `layoutInflater` is Java's getLayoutInflater(). Kotlin lets you read Java getters as properties.
        setContentView(binding.root)

        // Use our MaterialToolbar as the app bar, so the Navigation component can set its title.
        setSupportActionBar(binding.toolbar)

        /*
         * KOTLIN NOTE - `as` is a cast. Java: (NavHostFragment) supportFragmentManager.findFragmentById(...)
         * If the cast is wrong it throws ClassCastException, same as Java.
         */
        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController

        // Top-level screens (no Up arrow). Home is the only one for now.
        appBarConfiguration = AppBarConfiguration(setOf(R.id.homeFragment))
        // Updates the app bar title from each screen's android:label and shows the Up arrow when needed.
        setupActionBarWithNavController(navController, appBarConfiguration)

        applyWindowInsets()
    }

    /**
     * Because we draw edge-to-edge, we must keep content out from under the system bars:
     * - the navy app bar grows by the status-bar height (navy shows behind the clock and icons),
     * - the screen content gets padding above the gesture / navigation bar.
     *
     * KOTLIN NOTE - LAMBDA: `{ view, insets -> ... }` is an anonymous function.
     * Java equivalent: (view, insets) -> { ... }. The last expression in a lambda is its
     * return value, so `insets` on the last line is returned (no `return` keyword).
     * When a lambda is the LAST argument, Kotlin lets you write it after the parentheses.
     */
    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.appBar) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            // updatePadding is an extension function from core-ktx (explained in a later task):
            // it changes only the sides we name and keeps the rest.
            view.updatePadding(top = bars.top, left = bars.left, right = bars.right)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.navHostFragment) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(left = bars.left, right = bars.right, bottom = bars.bottom)
            insets
        }
    }

    /** Makes the app bar's Up arrow behave like Back. */
    override fun onSupportNavigateUp(): Boolean {
        /*
         * The toolbar's Up arrow should behave exactly like the system Back button, so a screen
         * that intercepts Back (Scoring asks "Match saved, go to Home?") also catches Up.
         * Every screen below Home is one step deep, so Back and Up go to the same place.
         */
        if (navController.previousBackStackEntry != null) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        // `||` works like Java: if navigateUp() returns false, ask the parent class.
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }
}
