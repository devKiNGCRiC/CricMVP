package com.devking.cricmvp.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import com.devking.cricmvp.BuildConfig
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.FragmentAboutBinding
import com.devking.cricmvp.databinding.ItemAboutLinkBinding
import com.google.android.material.snackbar.Snackbar

/**
 * About screen: app name, installed version, the privacy promise, and links to the privacy
 * policy, the source code and the licence (the Play Store expects the privacy policy to be
 * reachable from inside the app).
 *
 * MVVM role: VIEW only. There is no ViewModel because there is no state: nothing loads,
 * nothing changes, nothing needs to survive rotation. MVVM adds a ViewModel when a screen
 * has data to hold, not by rule.
 */
class AboutFragment : Fragment() {

    private var _binding: FragmentAboutBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAboutBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        /*
         * BuildConfig is a class Gradle generates from build.gradle.kts (turned on there with
         * buildFeatures.buildConfig). VERSION_NAME / VERSION_CODE are the values in defaultConfig,
         * so this text can never fall out of step with the version in the Play Store.
         */
        binding.version.text = getString(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

        // An <include> with an id becomes a nested binding (ItemAboutLinkBinding) for that row.
        link(binding.privacy, R.string.about_privacy, R.string.about_privacy_summary, R.string.url_privacy)
        link(binding.source, R.string.about_source, R.string.about_source_summary, R.string.url_source)
        link(binding.licence, R.string.about_licence, R.string.about_licence_summary, R.string.url_licence)
    }

    /*
     * KOTLIN NOTE - `@StringRes` is an annotation on a parameter: Lint then warns if someone
     * passes a colour or layout id where a string id belongs. Java uses the same annotation
     * (it's from androidx.annotation), so this one works the same in both languages.
     */
    private fun link(row: ItemAboutLinkBinding, @StringRes title: Int, @StringRes summary: Int, @StringRes url: Int) {
        row.title.setText(title)
        row.summary.setText(summary)
        row.root.setOnClickListener { open(getString(url)) }
    }

    /** Opens the link in the user's browser. A phone with no browser gets a message instead of a crash. */
    private fun open(url: String) {
        // KOTLIN NOTE - `"...".toUri()` is a core-ktx extension for Java's Uri.parse("...").
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (_: ActivityNotFoundException) {
            // KOTLIN NOTE - `_` names a caught exception we don't use (Java must still name it, e.g. `e`).
            Snackbar.make(binding.root, R.string.about_no_browser, Snackbar.LENGTH_LONG).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
