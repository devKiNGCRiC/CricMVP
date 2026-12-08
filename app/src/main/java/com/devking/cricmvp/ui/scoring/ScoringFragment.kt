package com.devking.cricmvp.ui.scoring

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.navArgs
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.FragmentScoringBinding

/**
 * Scoring screen. Task 6 only adds the destination so "Start match" has somewhere to go;
 * Task 7 builds the real ball-by-ball scoring UI here.
 */
class ScoringFragment : Fragment() {

    private var _binding: FragmentScoringBinding? = null
    private val binding get() = _binding!!

    /** Safe Args: reads the `matchId` argument declared in nav_graph.xml, already typed as Long. */
    private val args: ScoringFragmentArgs by navArgs()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentScoringBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.placeholder.text = getString(R.string.scoring_placeholder, args.matchId)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
