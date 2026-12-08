package com.devking.cricmvp.ui.scoring

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.viewModels
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.SheetPickerBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/**
 * Base class for the scoring bottom sheets (openers, bowler, batter, wicket).
 *
 * Each sheet is a list of SECTIONS: a label and a row of choice chips ("Rohit", "Virat"...).
 * The chosen ids live in [picks], which is saved on rotation, so a half-filled sheet survives.
 *
 * MVVM: a sheet reads the screen's state from the SAME ScoringViewModel as the Fragment
 * (`viewModels({ requireParentFragment() })`) and sends the final choice to it. It never
 * writes to the database itself.
 *
 * KOTLIN NOTE - `abstract class` works like Java's: subclasses must implement the `abstract` members.
 */
abstract class PickerSheet : BottomSheetDialogFragment() {

    /** Shared with ScoringFragment: the sheet is shown with the Fragment's childFragmentManager. */
    protected val viewModel: ScoringViewModel by viewModels({ requireParentFragment() }) { ScoringViewModel.Factory }

    private var _binding: SheetPickerBinding? = null
    protected val binding get() = _binding!!

    /** Section key -> chosen id. */
    protected val picks = mutableMapOf<String, Long>()

    protected val state: ScoringUiState get() = viewModel.uiState.value

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetPickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val saved = savedInstanceState?.getBundle(KEY_PICKS)
        if (saved != null) {
            saved.keySet().forEach { picks[it] = saved.getLong(it) }
        } else {
            setDefaults()
        }
        binding.confirm.setOnClickListener {
            onConfirm()
            dismiss()
        }
        rebuild()
    }

    override fun onStart() {
        super.onStart()
        // Open fully: these sheets are short, and a half-open sheet hides the Confirm button.
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // KOTLIN NOTE - `for ((key, id) in map)` destructures each map entry into its key and value.
        val saved = Bundle()
        for ((key, id) in picks) saved.putLong(key, id)
        outState.putBundle(KEY_PICKS, saved)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /** Pre-select sensible choices the first time the sheet opens. */
    protected open fun setDefaults() = Unit

    /** Add this sheet's sections to `binding.sections`, using [section]. */
    protected abstract fun buildSections()

    /** True when everything required is picked; enables Confirm. */
    protected abstract fun isComplete(): Boolean

    /** Send the picks to the ViewModel. */
    protected abstract fun onConfirm()

    /** Redraw every section from [picks]. Called when a choice changes what the other sections show. */
    protected fun rebuild() {
        binding.sections.removeAllViews()
        buildSections()
        binding.confirm.isEnabled = isComplete()
    }

    /**
     * One labelled row of single-choice chips.
     * @param refresh true when picking here changes other sections (then the whole sheet redraws).
     */
    protected fun section(key: String, @StringRes label: Int, options: List<Pair<Long, String>>, refresh: Boolean = false) {
        val context = requireContext()
        val heading = TextView(context).apply {
            TextViewCompat.setTextAppearance(this, R.style.TextAppearance_CricMVP_TitleSmall)
            setText(label)
            setPadding(0, resources.getDimensionPixelSize(R.dimen.sheet_section_gap), 0, 0)
        }
        val group = ChipGroup(context).apply {
            isSingleSelection = true
            isSelectionRequired = picks[key] != null
            isSaveEnabled = false // the selection is restored from `picks`, not by the view system
        }
        for ((id, text) in options) {
            val chip = layoutInflater.inflate(R.layout.item_choice_chip, group, false) as Chip
            chip.text = text
            chip.isSaveEnabled = false
            chip.isChecked = picks[key] == id
            chip.setOnClickListener {
                picks[key] = id
                if (refresh) {
                    rebuild()
                } else {
                    group.isSelectionRequired = true
                    binding.confirm.isEnabled = isComplete()
                }
            }
            group.addView(chip)
        }
        binding.sections.addView(heading, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        binding.sections.addView(group)
    }

    /** Show the help line under the title. */
    protected fun help(text: CharSequence?) {
        binding.help.text = text
        binding.help.visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
    }

    /** Offer "Undo last ball" for sheets that follow a ball (wicket -> batter, over -> bowler). */
    protected fun offerUndo() {
        binding.secondary.visibility = View.VISIBLE
        binding.secondary.setOnClickListener {
            viewModel.undo()
            dismiss()
        }
    }

    companion object {
        private const val KEY_PICKS = "picks"
    }
}
