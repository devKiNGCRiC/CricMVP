package com.devking.cricmvp.ui.scoring

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.SheetZonePickerBinding
import com.devking.cricmvp.domain.model.WicketType
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * Pro mode: "Where did it go?" for the ball that was just saved.
 *
 * ScoringFragment opens it whenever `uiState.zoneBall` is set (state, not an event, so it comes
 * back after rotation or the app being killed). Tapping a zone saves it on that ball; Skip,
 * Back or swiping the sheet away all mean "no zone", so scoring is never blocked.
 *
 * MVVM role: VIEW. It shows the ScoringViewModel's question and sends the answer back.
 */
class ZonePickerSheet : BottomSheetDialogFragment() {

    private val viewModel: ScoringViewModel by viewModels({ requireParentFragment() }) { ScoringViewModel.Factory }

    private var _binding: SheetZonePickerBinding? = null
    private val binding get() = _binding!!

    /** True once a zone was picked, so closing the sheet afterwards isn't taken as a skip. */
    private var answered = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetZonePickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val state = viewModel.uiState.value
        val ball = state.zoneBall
        if (ball == null) {
            dismiss()
            return
        }
        val name = state.name(ball.strikerId)
        binding.subtitle.text = if (ball.wicketType == WicketType.CAUGHT) {
            getString(R.string.sheet_zone_caught, name)
        } else {
            getString(R.string.sheet_zone_runs, name, resources.getQuantityString(R.plurals.runs_count, ball.runsOffBat, ball.runsOffBat))
        }
        binding.picker.onZonePicked = { zone ->
            answered = true
            viewModel.setZone(zone)
            dismiss()
        }
        binding.skip.setOnClickListener { dismiss() } // onDismiss records the skip
    }

    override fun onStart() {
        super.onStart()
        // Open fully: half a field is no use.
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        // Skip, Back, a tap outside or a swipe down: all leave this ball without a zone.
        // Not when the Activity is only being recreated (rotation): the sheet comes back by itself.
        if (!answered && activity?.isChangingConfigurations != true) viewModel.skipZone()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "zone"
    }
}
