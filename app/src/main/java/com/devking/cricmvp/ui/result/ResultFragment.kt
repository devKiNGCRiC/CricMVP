package com.devking.cricmvp.ui.result

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.FragmentResultBinding
import com.devking.cricmvp.databinding.ItemPointsRowBinding
import kotlinx.coroutines.launch

/**
 * The result screen: the winner, the Player of the Match with the full points breakdown, and the
 * next best performers.
 *
 * MVVM role: VIEW. ResultViewModel has already turned every number into text.
 * Reached from the scoring screen the moment a match ends, and from Home for finished matches.
 */
class ResultFragment : Fragment() {

    private var _binding: FragmentResultBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ResultViewModel by viewModels { ResultViewModel.Factory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentResultBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.scorecardButton.setOnClickListener {
            // Safe Args: ResultFragmentArgs reads the matchId this screen was opened with.
            val matchId = ResultFragmentArgs.fromBundle(requireArguments()).matchId
            findNavController().navigate(ResultFragmentDirections.actionResultToScorecard(matchId))
        }
        binding.cardsButton.setOnClickListener {
            val matchId = ResultFragmentArgs.fromBundle(requireArguments()).matchId
            findNavController().navigate(ResultFragmentDirections.actionResultToCards(matchId))
        }
        binding.homeButton.setOnClickListener {
            // Pop everything above Home (result, and scoring if we came from there).
            findNavController().popBackStack(R.id.homeFragment, false)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: ResultUiState) {
        if (state.loading) return
        if (findNavController().currentDestination?.id == R.id.resultFragment) {
            (requireActivity() as AppCompatActivity).supportActionBar?.title =
                getString(R.string.match_title, state.teamA, state.teamB)
        }
        binding.result.text = state.result
        binding.scores.text = state.scores.joinToString("\n")

        val potm = state.potm
        binding.potmCard.isVisible = potm != null
        binding.noPotm.isVisible = potm == null
        if (potm != null) {
            binding.potmName.text = potm.name
            binding.potmTeam.text = potm.team
            binding.potmFigures.text = potm.figures
            binding.potmTotal.text = potm.total
            binding.potmTotal.contentDescription = getString(R.string.potm_points, potm.total)
            binding.potmRows.removeAllViews()
            potm.rows.forEach { row ->
                ItemPointsRowBinding.inflate(layoutInflater, binding.potmRows, true).apply {
                    label.setText(row.label)
                    value.text = row.value
                }
            }
        }

        binding.othersTitle.isVisible = state.others.isNotEmpty()
        binding.others.removeAllViews()
        state.others.forEach { other ->
            ItemPointsRowBinding.inflate(layoutInflater, binding.others, true).apply {
                label.text = getString(R.string.home_team_score, other.name, "(${other.team})")
                value.text = getString(R.string.potm_points, other.total)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
