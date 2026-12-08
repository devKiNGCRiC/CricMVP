package com.devking.cricmvp.ui.scorecard

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.FragmentScorecardBinding
import com.devking.cricmvp.databinding.ItemBattingRowBinding
import com.devking.cricmvp.databinding.ItemBowlingRowBinding
import com.devking.cricmvp.databinding.ItemWagonWheelBinding
import com.devking.cricmvp.ui.common.labelRes
import com.google.android.material.color.MaterialColors
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

/**
 * The scorecard screen: one tab per innings.
 *
 * MVVM role: VIEW. ScorecardViewModel hands over finished text (InningsCard); this class only
 * inflates rows and fills them in.
 *
 * Why LinearLayouts and not a RecyclerView for the rows? A gully innings has at most 11 batters
 * and a handful of bowlers, all on screen inside one scrolling page. A RecyclerView only pays off
 * for long lists; here it would add an adapter for no gain.
 */
class ScorecardFragment : Fragment() {

    private var _binding: FragmentScorecardBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScorecardViewModel by viewModels { ScorecardViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentScorecardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            // KOTLIN NOTE - `object : Interface { ... }` is an anonymous class (Java: new Interface() { ... }).
            override fun onTabSelected(tab: TabLayout.Tab) {
                viewModel.selectTab(tab.position)
                renderInnings(viewModel.uiState.value)
                binding.scroll.scrollTo(0, 0)
            }
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: ScorecardUiState) {
        if (state.loading) return
        // Only set the app-bar title while this screen is on top; see ScoringFragment for why.
        if (findNavController().currentDestination?.id == R.id.scorecardFragment) {
            (requireActivity() as AppCompatActivity).supportActionBar?.title =
                getString(R.string.match_title, state.teamA, state.teamB)
        }
        binding.result.text = state.result

        // Rebuild the tabs only when the number of innings changes (never on every emission).
        val tabs = binding.tabs
        if (tabs.tabCount != state.innings.size) {
            val wanted = viewModel.selectedTab.coerceIn(0, (state.innings.size - 1).coerceAtLeast(0))
            tabs.removeAllTabs()
            state.innings.forEachIndexed { index, card ->
                // `setSelected = index == wanted` fires onTabSelected once, for the saved tab.
                tabs.addTab(tabs.newTab().setText(card.teamName), index == wanted)
            }
        }
        tabs.isVisible = state.innings.isNotEmpty()
        renderInnings(state)
    }

    private fun renderInnings(state: ScorecardUiState) {
        val card = state.innings.getOrNull(binding.tabs.selectedTabPosition)
        binding.empty.isVisible = card == null
        binding.inningsContent.isVisible = card != null
        if (card == null) return

        binding.batting.removeAllViews()
        battingRow(binding.batting).header()
        card.batting.forEach { row -> battingRow(binding.batting).bind(row) }

        binding.extras.text = card.extras
        binding.total.text = card.total
        binding.yetToBat.isVisible = card.yetToBat.isNotEmpty()
        binding.yetToBat.text = getString(R.string.scorecard_yet_to_bat, card.yetToBat.joinToString(", "))
        binding.fallOfWickets.text =
            card.fallOfWickets.joinToString(", ").ifEmpty { getString(R.string.scorecard_no_wickets) }

        renderWheels(state, card)

        binding.bowling.removeAllViews()
        bowlingRow(binding.bowling).header()
        card.bowling.forEach { row -> bowlingRow(binding.bowling).bind(row) }
    }

    /** Pro matches: one small wagon wheel per batter who has at least one placed shot. */
    private fun renderWheels(state: ScorecardUiState, card: InningsCard) {
        val batters = if (state.isPro) card.batting.filter { it.shots.isNotEmpty() } else emptyList()
        binding.wheelsSection.isVisible = batters.isNotEmpty()
        binding.wheels.removeAllViews()
        for (row in batters) {
            val tile = ItemWagonWheelBinding.inflate(layoutInflater, binding.wheels, true)
            tile.wheel.setShots(row.shots)
            tile.name.text = row.name
            tile.figures.text = getString(R.string.scorecard_wheel_caption, row.runs, row.balls)
            // TalkBack can't see a drawing, so describe it: "Wagon wheel for Rohit: 4 to Cover, 1 to Point".
            val spoken = row.shots.joinToString(", ") { (zone, runs) ->
                getString(R.string.a11y_wagon_wheel_shot, runs, getString(zone.labelRes()))
            }
            tile.wheel.contentDescription = getString(R.string.a11y_wagon_wheel, row.name, spoken)
        }
    }

    // Inflate a row straight into its container (attachToParent = true).
    private fun battingRow(parent: LinearLayout) = ItemBattingRowBinding.inflate(layoutInflater, parent, true)
    private fun bowlingRow(parent: LinearLayout) = ItemBowlingRowBinding.inflate(layoutInflater, parent, true)

    /*
     * KOTLIN NOTE - EXTENSION FUNCTIONS on generated binding classes: `ItemBattingRowBinding.bind(row)`
     * reads as if ViewBinding had a bind method for our data. Java: a static helper
     * bindBattingRow(binding, row).
     */
    // Plain digits on purpose: overs ("3.2") and rates are built with Locale.ROOT in the ViewModel,
    // so whole numbers use the same digits and every column on the card reads consistently.
    @SuppressLint("SetTextI18n")
    private fun ItemBattingRowBinding.bind(row: BattingRow) {
        name.text = row.name
        howOut.text = row.howOut
        runs.text = row.runs.toString()
        balls.text = row.balls.toString()
        fours.text = row.fours.toString()
        sixes.text = row.sixes.toString()
        strikeRate.text = row.strikeRate
        // Not-out batters' names in the theme's green (India green; a lighter green in dark mode),
        // the usual scorecard cue for "still batting / never dismissed".
        if (row.notOut) name.setTextColor(MaterialColors.getColor(name, com.google.android.material.R.attr.colorSecondary))
    }

    private fun ItemBattingRowBinding.header() {
        name.setText(R.string.scorecard_batter)
        howOut.isVisible = false
        column(runs, R.string.col_runs, R.string.a11y_col_runs)
        column(balls, R.string.col_balls, R.string.a11y_col_balls)
        column(fours, R.string.col_fours, R.string.a11y_col_fours)
        column(sixes, R.string.col_sixes, R.string.a11y_col_sixes)
        column(strikeRate, R.string.col_strike_rate, R.string.a11y_col_strike_rate)
        headerLabel(name)
    }

    // Plain digits on purpose: overs ("3.2") and rates are built with Locale.ROOT in the ViewModel,
    // so whole numbers use the same digits and every column on the card reads consistently.
    @SuppressLint("SetTextI18n")
    private fun ItemBowlingRowBinding.bind(row: BowlingRow) {
        name.text = row.name
        overs.text = row.overs
        maidens.text = row.maidens.toString()
        runs.text = row.runs.toString()
        wickets.text = row.wickets.toString()
        economy.text = row.economy
    }

    private fun ItemBowlingRowBinding.header() {
        name.setText(R.string.scorecard_bowler)
        column(overs, R.string.col_overs, R.string.a11y_col_overs)
        column(maidens, R.string.col_maidens, R.string.a11y_col_maidens)
        column(runs, R.string.col_runs, R.string.a11y_col_runs)
        column(wickets, R.string.col_wickets, R.string.a11y_col_wickets)
        column(economy, R.string.col_economy, R.string.a11y_col_economy)
        headerLabel(name)
    }

    /** A header cell: short label on screen ("SR"), full word for screen readers ("Strike rate"). */
    private fun column(view: TextView, @StringRes label: Int, @StringRes spoken: Int) {
        view.setText(label)
        view.contentDescription = getString(spoken)
        headerLabel(view)
    }

    private fun headerLabel(view: TextView) {
        TextViewCompat.setTextAppearance(view, R.style.TextAppearance_CricMVP_LabelMedium)
        view.setTextColor(MaterialColors.getColor(view, com.google.android.material.R.attr.colorOnSurfaceVariant))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
