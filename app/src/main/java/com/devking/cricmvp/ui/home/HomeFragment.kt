package com.devking.cricmvp.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.FragmentHomeBinding
import com.devking.cricmvp.domain.model.MatchStatus
import kotlinx.coroutines.launch

/**
 * Home screen: the match in progress (a "Resume" banner), past matches, and "New match".
 *
 * MVVM role: this is the VIEW layer. It draws HomeUiState and forwards taps; HomeViewModel owns
 * the data. Navigation lives here because it needs the Fragment's NavController.
 *
 * KOTLIN NOTES (first time these appear in the project):
 *
 * - `class HomeFragment : Fragment()`  ->  Java: `public class HomeFragment extends Fragment`.
 *   Kotlin uses `:` for both "extends" and "implements". The `()` calls the parent's constructor.
 *   Classes are `public` and `final` by default in Kotlin (Java's default is package-private, non-final).
 *
 * - `override fun` -> Java's `@Override public void`. In Kotlin `override` is a required keyword,
 *   not an optional annotation, so you can't accidentally fail to override.
 */
class HomeFragment : Fragment() {

    /*
     * VIEWBINDING + NULL SAFETY
     *
     * `var` = a variable that can be reassigned (like a normal Java field).
     * `val` = read-only, assigned once (like Java `final`).
     *
     * `FragmentHomeBinding?` - the `?` means "this can be null". Kotlin types are NOT
     * nullable unless you add `?`. The compiler then forces you to handle null before
     * using it, which removes most NullPointerExceptions. In Java every object can be null.
     *
     * Why nullable here: a Fragment's views are destroyed (onDestroyView) while the Fragment
     * object itself can live on (e.g. in the back stack). Holding the binding after that
     * would leak the old views, so we set it back to null.
     */
    private var _binding: FragmentHomeBinding? = null

    /*
     * A read-only PROPERTY with a custom getter: every time code reads `binding`,
     * `get() = _binding!!` runs. `!!` means "I promise it's not null; crash if it is".
     * We only use `binding` between onCreateView and onDestroyView, where it's always set.
     * Java equivalent: private FragmentHomeBinding getBinding() { return Objects.requireNonNull(_binding); }
     */
    private val binding get() = _binding!!

    // `by viewModels` keeps one HomeViewModel per Fragment, surviving rotation.
    private val viewModel: HomeViewModel by viewModels { HomeViewModel.Factory }

    private val adapter = MatchHistoryAdapter(
        onClick = ::open,
        onDelete = { row -> DeleteMatchDialog.newInstance(row).show(childFragmentManager, DeleteMatchDialog.TAG) },
    )

    /*
     * Parameters are written `name: Type` (type after the name, opposite of Java).
     * `container: ViewGroup?` can be null; `inflater: LayoutInflater` cannot.
     * `: View` after the parentheses is the return type.
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // FragmentHomeBinding was generated from fragment_home.xml by ViewBinding.
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.history.adapter = adapter
        // The ⋮ menu (About) shows only while Home is on screen: the menu is tied to this view's lifecycle.
        requireActivity().addMenuProvider(menuProvider, viewLifecycleOwner, Lifecycle.State.RESUMED)

        binding.newMatch.setOnClickListener {
            // One live match at a time: scoring two at once in a gully game is almost always a
            // mistake, and the second would push the first out of the Resume banner.
            val live = viewModel.uiState.value.resume
            if (live != null) {
                FinishFirstDialog.newInstance(live).show(childFragmentManager, FinishFirstDialog.TAG)
            } else {
                // Navigate along the arrow declared in nav_graph.xml (home -> new match).
                findNavController().navigate(R.id.action_home_to_newMatch)
            }
        }
        binding.resumeButton.setOnClickListener { viewModel.uiState.value.resume?.let { open(it) } }
        binding.resumeCard.setOnClickListener { viewModel.uiState.value.resume?.let { open(it) } }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // KOTLIN NOTE - `::render` is a function reference: pass the function itself as the lambda.
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: HomeUiState) {
        if (state.loading) return // stay blank for the first few ms instead of flashing "No matches yet"
        val live = state.resume
        // KOTLIN NOTE - `isVisible = true/false` is an androidx extension for VISIBLE/GONE.
        binding.resumeCard.isVisible = live != null
        if (live != null) {
            binding.resumeTeams.text = getString(R.string.match_title, live.teamA, live.teamB)
            binding.resumeScore.text = listOfNotNull(
                // `?.let { }` runs only when the score isn't null; listOfNotNull drops the nulls.
                live.scoreA?.let { getString(R.string.home_team_score, live.teamA, it) },
                live.scoreB?.let { getString(R.string.home_team_score, live.teamB, it) },
            ).joinToString("\n").ifEmpty { getString(R.string.home_resume_not_started) }
        }
        binding.historyTitle.isVisible = state.rows.isNotEmpty()
        binding.emptyState.isVisible = state.rows.isEmpty() && live == null
        adapter.submitList(state.rows)
    }

    /**
     * Where a card leads: a finished match to its result (winner + Player of the Match, then the
     * scorecard one tap away), an abandoned one straight to its scorecard, an unfinished one to scoring.
     */
    private fun open(row: MatchRow) {
        // Safe Args generated HomeFragmentDirections from nav_graph.xml: the matchId argument is type-checked.
        val action = when (row.status) {
            MatchStatus.IN_PROGRESS -> HomeFragmentDirections.actionHomeToScoring(row.id)
            MatchStatus.COMPLETED -> HomeFragmentDirections.actionHomeToResult(row.id)
            MatchStatus.ABANDONED -> HomeFragmentDirections.actionHomeToScorecard(row.id)
        }
        findNavController().navigate(action)
    }

    private val menuProvider = object : MenuProvider {
        override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) = menuInflater.inflate(R.menu.menu_home, menu)

        override fun onMenuItemSelected(menuItem: MenuItem): Boolean = when (menuItem.itemId) {
            R.id.action_about -> {
                findNavController().navigate(R.id.action_home_to_about)
                true
            }
            else -> false
        }
    }

    fun resume(matchId: Long) {
        findNavController().navigate(HomeFragmentDirections.actionHomeToScoring(matchId))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.history.adapter = null // the adapter outlives the view; don't let it hold the old RecyclerView
        _binding = null // release the views so they can be garbage collected
    }
}
