package com.devking.cricmvp.ui.cards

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
import androidx.viewpager2.widget.ViewPager2
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.FragmentPlayerCardsBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Swipe through every player's card and share the one on screen.
 *
 * MVVM role: VIEW. PlayerCardsViewModel builds the card data; CardRenderer draws and shares it.
 * Material: one main action ("Share card") as a full-width filled button under the content, and a
 * "3 of 11" position label because a pager alone doesn't say how many pages there are.
 */
class PlayerCardsFragment : Fragment() {

    private var _binding: FragmentPlayerCardsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PlayerCardsViewModel by viewModels { PlayerCardsViewModel.Factory }
    private val adapter = PlayerCardAdapter()

    private val pageCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            viewModel.page = position
            updateCounter()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPlayerCardsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.pager.adapter = adapter
        binding.pager.offscreenPageLimit = 1 // draw the neighbours too, so the peeking edges aren't blank
        // Neighbouring cards sit a little smaller and dimmer; the one in the middle is full size.
        binding.pager.setPageTransformer { page, position ->
            val distance = abs(position).coerceAtMost(1f)
            page.scaleY = 1f - 0.08f * distance
            page.alpha = 1f - 0.4f * distance
        }
        binding.pager.registerOnPageChangeCallback(pageCallback)
        binding.share.setOnClickListener { shareCurrent() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: PlayerCardsUiState) {
        if (state.loading) return
        if (findNavController().currentDestination?.id == R.id.playerCardsFragment) {
            (requireActivity() as AppCompatActivity).supportActionBar?.title =
                getString(R.string.match_title, state.teamA, state.teamB)
        }
        binding.empty.isVisible = state.cards.isEmpty()
        binding.share.isEnabled = state.cards.isNotEmpty()
        val firstTime = adapter.itemCount == 0
        adapter.submitList(state.cards) {
            // Restore the saved page once the pages exist (after rotation or process death).
            if (firstTime && viewModel.page in state.cards.indices) binding.pager.setCurrentItem(viewModel.page, false)
            updateCounter()
        }
    }

    private fun updateCounter() {
        val b = _binding ?: return
        val count = adapter.itemCount
        b.counter.isVisible = count > 0
        b.counter.text = getString(R.string.card_page, b.pager.currentItem + 1, count)
    }

    private fun shareCurrent() {
        val card = adapter.currentList.getOrNull(binding.pager.currentItem) ?: return
        binding.share.isEnabled = false // one share at a time
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                CardRenderer.share(requireContext(), CardRenderer.render(requireContext(), card), card)
            } catch (e: Exception) {
                // Disk full, or no app can receive an image: say so instead of crashing.
                Snackbar.make(binding.root, R.string.share_card_failed, Snackbar.LENGTH_LONG).show()
            } finally {
                _binding?.share?.isEnabled = true
            }
        }
    }

    override fun onDestroyView() {
        binding.pager.unregisterOnPageChangeCallback(pageCallback)
        binding.pager.adapter = null
        super.onDestroyView()
        _binding = null
    }
}
