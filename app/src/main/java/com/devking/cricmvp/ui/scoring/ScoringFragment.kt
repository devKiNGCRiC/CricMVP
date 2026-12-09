package com.devking.cricmvp.ui.scoring

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.FragmentScoringBinding
import com.devking.cricmvp.databinding.ItemPlayerFiguresBinding
import com.devking.cricmvp.domain.engine.formatOvers
import com.devking.cricmvp.domain.engine.runRate
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.InningsState
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.Phase
import com.devking.cricmvp.ui.common.StringProvider
import com.devking.cricmvp.ui.common.toText
import com.google.android.material.color.MaterialColors
import kotlinx.coroutines.launch

/**
 * The ball-by-ball scoring screen.
 *
 * MVVM role: the VIEW. It draws [ScoringUiState] and turns taps into ViewModel calls. It holds
 * no score of its own, so rotation, a phone call or the app being killed lose nothing: the
 * ViewModel (and behind it the database) already has every ball.
 *
 * Sheets open by themselves when the engine says a choice is needed (openers, next batter,
 * next bowler). If the scorer closes one, the "what next" card offers it again.
 */
class ScoringFragment : Fragment() {

    private var _binding: FragmentScoringBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScoringViewModel by viewModels { ScoringViewModel.Factory }

    /** "phase:logSize" of the last sheet opened automatically, so each prompt opens only once. */
    private var lastAutoSheet: String? = null

    /** Id of the ball the zone sheet was last opened for, so it opens once per ball. */
    private var lastZoneSheet: Long = 0L
    private var lastStatus: MatchStatus? = null

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            show(LeaveDialog(), LeaveDialog.TAG)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentScoringBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        lastAutoSheet = savedInstanceState?.getString(KEY_AUTO_SHEET)
        lastZoneSheet = savedInstanceState?.getLong(KEY_ZONE_SHEET) ?: 0L
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backCallback)
        requireActivity().addMenuProvider(menuProvider, viewLifecycleOwner, Lifecycle.State.RESUMED)
        wirePad()
        binding.strikerRow.role.isVisible = false
        binding.nonStrikerRow.role.isVisible = false
        binding.bowlerRow.marker.isVisible = false
        binding.bowlerRow.role.setText(R.string.bowling_label)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                // KOTLIN NOTE - `::render` is a function reference: pass the function itself as the lambda.
                launch { viewModel.leave.collect { findNavController().popBackStack() } }
                // The last ball finished the match: show the result and the Player of the Match.
                launch { viewModel.showResult.collect { openResult() } }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_AUTO_SHEET, lastAutoSheet)
        outState.putLong(KEY_ZONE_SHEET, lastZoneSheet)
    }

    /** Result screen on top of this one: Back returns here, where Undo can still reopen the match. */
    private fun openResult() {
        val nav = findNavController()
        if (nav.currentDestination?.id != R.id.scoringFragment) return // already moved on (double event)
        nav.navigate(ScoringFragmentDirections.actionScoringToResult(viewModel.matchId))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // ---------------------------------------------------------------- input

    private fun wirePad() = with(binding) {
        run0.setOnClickListener { viewModel.recordRuns(0, boundary = false) }
        run1.setOnClickListener { viewModel.recordRuns(1, boundary = false) }
        run2.setOnClickListener { viewModel.recordRuns(2, boundary = false) }
        run3.setOnClickListener { viewModel.recordRuns(3, boundary = false) }
        run4.setOnClickListener { viewModel.recordRuns(4, boundary = true) }
        run6.setOnClickListener { viewModel.recordRuns(6, boundary = true) }
        wide.setOnClickListener { showExtras(ExtrasRunsDialog.Kind.WIDE) }
        noBall.setOnClickListener { showExtras(ExtrasRunsDialog.Kind.NO_BALL) }
        bye.setOnClickListener { showExtras(ExtrasRunsDialog.Kind.BYE) }
        legBye.setOnClickListener { showExtras(ExtrasRunsDialog.Kind.LEG_BYE) }
        wicket.setOnClickListener { show(WicketSheet(), TAG_WICKET) }
        undo.setOnClickListener {
            if (viewModel.uiState.value.status == MatchStatus.COMPLETED) {
                show(UndoCompletedDialog(), UndoCompletedDialog.TAG)
            } else {
                viewModel.undo()
            }
        }
    }

    private fun showExtras(kind: ExtrasRunsDialog.Kind) = show(ExtrasRunsDialog.newInstance(kind), ExtrasRunsDialog.TAG)

    /** Show a dialog or sheet unless one with the same tag is already open. */
    private fun show(dialog: DialogFragment, tag: String) {
        // After onSaveInstanceState a fragment transaction would throw; the next render retries.
        if (childFragmentManager.isStateSaved || childFragmentManager.findFragmentByTag(tag) != null) return
        dialog.show(childFragmentManager, tag)
    }

    private val menuProvider = object : MenuProvider {
        override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) = menuInflater.inflate(R.menu.menu_scoring, menu)

        override fun onPrepareMenu(menu: Menu) {
            val inProgress = viewModel.uiState.value.status == MatchStatus.IN_PROGRESS
            menu.findItem(R.id.action_retire)?.isVisible = inProgress
            menu.findItem(R.id.action_abandon)?.isVisible = inProgress
        }

        override fun onMenuItemSelected(menuItem: MenuItem): Boolean = when (menuItem.itemId) {
            R.id.action_retire -> {
                val phase = viewModel.uiState.value.phase
                if (phase == Phase.IN_PLAY || phase == Phase.NEEDS_BOWLER) show(RetireDialog(), RetireDialog.TAG)
                true
            }
            R.id.action_abandon -> {
                show(AbandonDialog(), AbandonDialog.TAG)
                true
            }
            else -> false
        }
    }

    // ---------------------------------------------------------------- output

    private fun render(state: ScoringUiState) {
        val config = state.config ?: return
        val innings = state.innings ?: return

        // Only while this screen is the current one: a last update can arrive as we leave, and it
        // must not overwrite the next screen's title (Home would show the match name).
        if (findNavController().currentDestination?.id == R.id.scoringFragment) {
            (requireActivity() as AppCompatActivity).supportActionBar?.title =
                getString(R.string.match_title, config.teamAName, config.teamBName)
        }

        renderScoreboard(state, innings)
        renderPlayers(state, innings)
        renderOver(innings.currentOver)
        renderPrompt(state, innings)

        with(binding) {
            val score = state.canScore
            listOf(run0, run1, run2, run3, run4, run6, wide, noBall, bye, legBye, wicket).forEach { it.isEnabled = score }
            undo.isEnabled = state.canUndo && !state.isBusy
        }

        backCallback.isEnabled = state.status == MatchStatus.IN_PROGRESS
        if (state.status != lastStatus) {
            lastStatus = state.status
            requireActivity().invalidateMenu() // show or hide Retire / Abandon
        }
        manageSheets(state)
    }

    private fun renderScoreboard(state: ScoringUiState, innings: InningsState) = with(binding) {
        val config = state.config ?: return@with
        battingTeam.text = getString(R.string.innings_label, config.teamName(innings.battingTeam), innings.number)
        score.text = getString(R.string.score_format, innings.runs, innings.wickets)
        overs.text = getString(R.string.overs_format, formatOvers(innings.legalBalls), config.oversPerInnings)
        crr.text = getString(R.string.crr_format, runRate(innings.runs, innings.legalBalls))

        val target = innings.target
        target?.let { this.target.text = getString(R.string.target_format, it) }
        this.target.isVisible = target != null

        val needed = if (target != null) target - innings.runs else 0
        val ballsLeft = config.ballsPerInnings - innings.legalBalls
        val chasing = target != null && !innings.isComplete && needed > 0 && ballsLeft > 0
        rrr.isVisible = chasing
        need.isVisible = chasing
        if (chasing) {
            rrr.text = getString(R.string.rrr_format, runRate(needed, ballsLeft))
            // getQuantityString picks "ball" or "balls" from ballsLeft (the 2nd argument), then formats.
            need.text = resources.getQuantityString(R.plurals.need_format, ballsLeft, needed, ballsLeft)
        }
    }

    private fun renderPlayers(state: ScoringUiState, innings: InningsState) {
        fun batter(row: ItemPlayerFiguresBinding, id: Long?, onStrike: Boolean) {
            val line = innings.batting.firstOrNull { it.playerId == id }
            row.root.isVisible = id != null
            row.name.text = state.name(id)
            row.figures.text = getString(R.string.batter_figures, line?.runs ?: 0, line?.balls ?: 0)
            row.marker.visibility = if (onStrike) View.VISIBLE else View.INVISIBLE
            row.root.contentDescription = if (onStrike) getString(R.string.cd_on_strike, state.name(id)) else null
        }
        batter(binding.strikerRow, innings.strikerId, onStrike = true)
        batter(binding.nonStrikerRow, innings.nonStrikerId, onStrike = false)

        // Between overs there is no current bowler yet: keep showing the last one.
        val bowlerId = innings.bowlerId ?: innings.lastOverBowlerId
        val line = innings.bowling.firstOrNull { it.playerId == bowlerId }
        binding.bowlerRow.root.isVisible = bowlerId != null
        binding.bowlerRow.name.text = state.name(bowlerId)
        binding.bowlerRow.figures.text = line?.let {
            getString(R.string.bowler_figures, formatOvers(it.legalBalls), it.maidens, it.runsConceded, it.wickets)
        }
    }

    private fun renderOver(balls: List<Delivery>) {
        val row = binding.overBalls
        row.removeAllViews()
        if (balls.isEmpty()) {
            row.addView(TextView(requireContext()).apply {
                setText(R.string.this_over_empty)
                setTextColor(MaterialColors.getColor(row, com.google.android.material.R.attr.colorOnSurfaceVariant))
            })
            return
        }
        val size = resources.getDimensionPixelSize(R.dimen.ball_chip_size)
        val gap = resources.getDimensionPixelSize(R.dimen.ball_chip_gap)
        for (ball in balls) {
            val (text, kind) = ball.label() // destructuring the Pair from BallLabel.kt
            val (background, foreground) = colorsFor(kind, row)
            val chip = TextView(requireContext()).apply {
                this.text = text
                gravity = Gravity.CENTER
                minWidth = size
                setPadding(gap, 0, gap, 0)
                TextViewCompat.setTextAppearance(this, R.style.TextAppearance_CricMVP_TitleSmall)
                setTextColor(foreground)
                setBackgroundResource(R.drawable.ball_chip)
                backgroundTintList = ColorStateList.valueOf(background)
            }
            row.addView(chip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, size).apply { marginEnd = gap })
        }
    }

    /** Ball colours from the design system: yellow four, saffron six, red wicket, orange extras. */
    private fun colorsFor(kind: BallKind, view: View): Pair<Int, Int> {
        val context = requireContext()
        val navy = ContextCompat.getColor(context, R.color.chakra_navy_deep)
        return when (kind) {
            BallKind.FOUR -> ContextCompat.getColor(context, R.color.ball_four) to navy
            BallKind.SIX -> ContextCompat.getColor(context, R.color.ball_six) to navy
            BallKind.WICKET -> ContextCompat.getColor(context, R.color.ball_wicket) to ContextCompat.getColor(context, R.color.white)
            BallKind.EXTRA -> ContextCompat.getColor(context, R.color.ball_extra) to navy
            BallKind.DOT, BallKind.RUNS ->
                MaterialColors.getColor(view, com.google.android.material.R.attr.colorSurfaceContainerHighest) to
                    MaterialColors.getColor(view, com.google.android.material.R.attr.colorOnSurface)
        }
    }

    /** The "what next" card: shown whenever the pad alone can't move the match on. */
    private fun renderPrompt(state: ScoringUiState, innings: InningsState) = with(binding) {
        val config = state.config ?: return@with
        val strings = StringProvider { id, args -> getString(id, *args) }
        // The card's text, plus its button: (button label, what the button does). null = no card.
        val prompt: Pair<String, Pair<Int, () -> Unit>>? = when {
            state.status == MatchStatus.ABANDONED ->
                getString(R.string.result_abandoned) to (R.string.action_done to { findNavController().popBackStack(); Unit })
            state.phase == Phase.COMPLETED || state.status == MatchStatus.COMPLETED ->
                (state.resultText ?: state.match?.result.toText(strings, config, MatchStatus.COMPLETED)) to
                    (R.string.action_see_result to { openResult() })
            state.phase == Phase.INNINGS_BREAK ->
                getString(R.string.prompt_break, config.teamName(innings.battingTeam.other()), innings.runs + 1) to
                    (R.string.action_start_innings_two to { show(OpenersSheet(), TAG_OPENERS) })
            state.phase == Phase.NEEDS_OPENERS ->
                getString(R.string.prompt_openers) to (R.string.action_pick_openers to { show(OpenersSheet(), TAG_OPENERS) })
            state.phase == Phase.NEEDS_BATTER ->
                getString(R.string.prompt_batter) to (R.string.action_pick_batter to { show(NewBatterSheet(), TAG_BATTER) })
            state.phase == Phase.NEEDS_BOWLER ->
                getString(R.string.prompt_bowler) to (R.string.action_pick_bowler to { show(BowlerSheet(), TAG_BOWLER) })
            else -> null
        }
        promptCard.isVisible = prompt != null
        if (prompt != null) {
            val (text, action) = prompt
            promptText.text = text
            promptAction.setText(action.first)
            promptAction.isEnabled = !state.isBusy
            promptAction.setOnClickListener { action.second() }
        }
    }

    /**
     * Open the sheet the engine asks for (once per change), and close sheets that no longer fit,
     * e.g. the batter sheet after the scorer tapped "Undo last ball" in it.
     */
    private fun manageSheets(state: ScoringUiState) {
        val phase = state.phase
        val fits = mapOf(
            TAG_OPENERS to (phase == Phase.NEEDS_OPENERS || phase == Phase.INNINGS_BREAK),
            TAG_BATTER to (phase == Phase.NEEDS_BATTER),
            TAG_BOWLER to (phase == Phase.NEEDS_BOWLER),
            TAG_WICKET to (phase == Phase.IN_PLAY),
            ExtrasRunsDialog.TAG to (phase == Phase.IN_PLAY),
        )
        if (!state.isBusy && !childFragmentManager.isStateSaved) {
            for ((tag, ok) in fits) {
                val open = childFragmentManager.findFragmentByTag(tag) as? DialogFragment
                if (open != null && (!ok || state.status != MatchStatus.IN_PROGRESS)) open.dismiss()
            }
        }

        // Pro mode: "where did it go?" comes first, even on the winning shot. The next batter or
        // bowler sheet waits until it is answered or skipped (lastAutoSheet is not updated here).
        // Once per ball: show() commits asynchronously, so two quick renders would both see "no
        // sheet yet" and stack two sheets; the second would swallow the next tap on the pad.
        val zoneFor = state.zoneFor
        if (zoneFor != null) {
            if (zoneFor != lastZoneSheet && !childFragmentManager.isStateSaved) {
                show(ZonePickerSheet(), ZonePickerSheet.TAG)
                lastZoneSheet = zoneFor
            }
            return
        }

        if (state.isBusy || state.status != MatchStatus.IN_PROGRESS) return
        val key = "$phase:${state.logSize}"
        if (key == lastAutoSheet) return
        when (phase) {
            Phase.NEEDS_OPENERS -> show(OpenersSheet(), TAG_OPENERS)
            Phase.NEEDS_BATTER -> show(NewBatterSheet(), TAG_BATTER)
            Phase.NEEDS_BOWLER -> show(BowlerSheet(), TAG_BOWLER)
            else -> Unit
        }
        lastAutoSheet = key
    }

    private companion object {
        const val KEY_AUTO_SHEET = "autoSheet"
        const val KEY_ZONE_SHEET = "zoneSheet"
        const val TAG_OPENERS = "openers"
        const val TAG_BATTER = "batter"
        const val TAG_BOWLER = "bowler"
        const val TAG_WICKET = "wicket"
    }
}
