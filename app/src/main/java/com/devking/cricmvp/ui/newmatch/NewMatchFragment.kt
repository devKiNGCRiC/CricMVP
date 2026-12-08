package com.devking.cricmvp.ui.newmatch

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.FragmentNewMatchBinding
import com.devking.cricmvp.databinding.ItemPlayerNameBinding
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.Team
import kotlinx.coroutines.launch

/**
 * New Match screen (VIEW layer).
 *
 * The pattern used on every screen of this app:
 *  1. User input  -> call a ViewModel function (e.g. viewModel.changeOvers(+1)).
 *  2. ViewModel   -> updates its StateFlow.
 *  3. This screen -> collects the StateFlow and redraws (render()).
 * Data flows one way, so the screen never gets out of sync with the ViewModel.
 */
class NewMatchFragment : Fragment() {

    private var _binding: FragmentNewMatchBinding? = null
    private val binding get() = _binding!!

    /*
     * KOTLIN NOTE - `by viewModels { factory }` is a PROPERTY DELEGATE: the first time `viewModel`
     * is read, it asks Android for this Fragment's ViewModel, creating it with the factory if
     * needed. After rotation you get the SAME instance back. Java: new ViewModelProvider(this, factory).get(...)
     */
    private val viewModel: NewMatchViewModel by viewModels { NewMatchViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNewMatchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        wireInputs()
        observeViewModel()
    }

    /** Step 1 of the pattern: every input forwards to the ViewModel. */
    private fun wireInputs() = with(binding) {
        // KOTLIN NOTE - `with(binding) { ... }`: inside the block `this` is the binding, so we can
        // write `teamA` instead of `binding.teamA`. Java has no equivalent shorthand.

        teamA.doAfterTextChanged { viewModel.setTeamAName(it.toString()) }
        teamB.doAfterTextChanged { viewModel.setTeamBName(it.toString()) }

        oversStepper.label.setText(R.string.overs_label)
        oversStepper.minus.contentDescription = getString(R.string.decrease_overs)
        oversStepper.plus.contentDescription = getString(R.string.increase_overs)
        oversStepper.minus.setOnClickListener { viewModel.changeOvers(-1) }
        oversStepper.plus.setOnClickListener { viewModel.changeOvers(+1) }

        playersStepper.label.setText(R.string.players_label)
        playersStepper.minus.contentDescription = getString(R.string.decrease_players)
        playersStepper.plus.contentDescription = getString(R.string.increase_players)
        playersStepper.minus.setOnClickListener { viewModel.changePlayers(-1) }
        playersStepper.plus.setOnClickListener { viewModel.changePlayers(+1) }

        // `_` = a lambda parameter we don't use (here: the group itself).
        battingFirstGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) viewModel.setBattingFirst(if (checkedId == R.id.bat_first_a) Team.A else Team.B)
        }
        modeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) viewModel.setScoringMode(if (checkedId == R.id.mode_pro) ScoringMode.PRO else ScoringMode.BASIC)
        }

        ruleLastMan.setOnCheckedChangeListener { _, on -> viewModel.setLastManStands(on) }
        ruleNoLbw.setOnCheckedChangeListener { _, on -> viewModel.setNoLbw(on) }
        ruleOneTip.setOnCheckedChangeListener { _, on -> viewModel.setOneTipOneHand(on) }

        startMatch.setOnClickListener { viewModel.startMatch() }
    }

    /** Step 3 of the pattern: collect the ViewModel's flows while the screen is visible. */
    private fun observeViewModel() {
        /*
         * KOTLIN NOTE - `repeatOnLifecycle(STARTED)` runs the block while the screen is visible,
         * cancels it when the app goes to the background, and restarts it on return. So we never
         * update views that aren't on screen. `launch` starts each collector as its own coroutine.
         */
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.form.collect { render(it) } }
                launch { viewModel.errors.collect { showErrors(it) } }
                launch {
                    viewModel.matchCreated.collect { matchId ->
                        // Safe Args generated NewMatchFragmentDirections from nav_graph.xml:
                        // the matchId argument is type-checked at compile time.
                        findNavController().navigate(NewMatchFragmentDirections.actionNewMatchToScoring(matchId))
                    }
                }
            }
        }
    }

    /** Draw the form. Only touch a view when its value actually changed (keeps the cursor still). */
    private fun render(form: NewMatchForm) = with(binding) {
        teamA.setTextIfChanged(form.teamAName)
        teamB.setTextIfChanged(form.teamBName)
        oversStepper.value.text = form.overs.toString()
        playersStepper.value.text = form.playersPerTeam.toString()

        // Show the real team names on the "batting first" buttons as they're typed.
        val nameA = form.teamAName.trim().ifEmpty { getString(R.string.team_1_hint) }
        val nameB = form.teamBName.trim().ifEmpty { getString(R.string.team_2_hint) }
        batFirstA.text = nameA
        batFirstB.text = nameB
        battingFirstGroup.check(if (form.battingFirst == Team.A) R.id.bat_first_a else R.id.bat_first_b)

        modeGroup.check(if (form.scoringMode == ScoringMode.PRO) R.id.mode_pro else R.id.mode_basic)
        modeHelp.setText(if (form.scoringMode == ScoringMode.PRO) R.string.mode_pro_help else R.string.mode_basic_help)

        ruleLastMan.isChecked = form.lastManStands
        ruleNoLbw.isChecked = form.noLbw
        ruleOneTip.isChecked = form.oneTipOneHand

        teamAPlayersTitle.text = nameA
        teamBPlayersTitle.text = nameB
        renderPlayerRows(teamAPlayers, Team.A, form.teamANames)
        renderPlayerRows(teamBPlayers, Team.B, form.teamBNames)
    }

    /** Add or remove rows so there's one per player, then fill in the names. */
    private fun renderPlayerRows(container: LinearLayout, team: Team, names: List<String>) {
        while (container.childCount > names.size) container.removeViewAt(container.childCount - 1)
        while (container.childCount < names.size) {
            val index = container.childCount
            val row = ItemPlayerNameBinding.inflate(layoutInflater, container, true)
            row.number.text = (index + 1).toString()
            row.nameLayout.hint = getString(R.string.player_hint, index + 1)
            row.name.doAfterTextChanged { viewModel.setPlayerName(team, index, it.toString()) }
        }
        names.forEachIndexed { index, name ->
            ItemPlayerNameBinding.bind(container.getChildAt(index)).name.setTextIfChanged(name)
        }
    }

    private fun showErrors(errors: List<FormError>) = with(binding) {
        teamALayout.error = if (FormError.TEAM_A_BLANK in errors) getString(R.string.error_team_blank) else null
        teamBLayout.error = when {
            FormError.TEAM_B_BLANK in errors -> getString(R.string.error_team_blank)
            FormError.SAME_TEAM_NAMES in errors -> getString(R.string.error_same_names)
            else -> null
        }
        if (errors.isNotEmpty()) scroll.smoothScrollTo(0, 0) // errors are at the top
    }

    /*
     * KOTLIN NOTE - a private EXTENSION FUNCTION on EditText, used only in this file.
     * Setting text moves the cursor to the start, so we skip it when nothing changed.
     */
    private fun EditText.setTextIfChanged(value: String) {
        if (text.toString() != value) setText(value)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
