package com.devking.cricmvp.ui.scoring

import android.app.Dialog
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import com.devking.cricmvp.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * The small run picker behind Wd, Nb, B and Lb.
 *  - Wide: runs the batters took on top of the 1-run penalty (scored as wides).
 *  - No-ball: runs off the bat on top of the penalty, including a four or six.
 *  - Bye / leg-bye: 1 to 4.
 * Material: a simple dialog (list of choices, a tap confirms) for one quick decision.
 *
 * A DialogFragment (not a bare AlertDialog) so it survives rotation.
 */
class ExtrasRunsDialog : DialogFragment() {

    enum class Kind { WIDE, NO_BALL, BYE, LEG_BYE }

    private val viewModel: ScoringViewModel by viewModels({ requireParentFragment() }) { ScoringViewModel.Factory }

    /** One row in the list: its text and what it records. */
    private class Choice(val text: String, val record: ScoringViewModel.() -> Unit)
    // KOTLIN NOTE - `ScoringViewModel.() -> Unit` is a lambda WITH RECEIVER: inside it, `this` is
    // the ViewModel, so the lambda can call recordExtra(...) directly.

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val kind = Kind.valueOf(requireArguments().getString(ARG_KIND)!!)
        val res = resources
        val choices: List<Choice> = when (kind) {
            Kind.WIDE -> listOf(Choice(getString(R.string.extras_wide_plain)) { recordExtra(true, false, 0, 0, 0) }) +
                (1..4).map { n -> Choice(res.getQuantityString(R.plurals.extras_wide_plus, n, n)) { recordExtra(true, false, n, 0, 0) } }
            Kind.NO_BALL -> listOf(Choice(getString(R.string.extras_no_ball_plain)) { recordExtra(false, true, 0, 0, 0) }) +
                (1..3).map { n -> Choice(res.getQuantityString(R.plurals.extras_no_ball_plus, n, n)) { recordExtra(false, true, 0, 0, n) } } +
                Choice(getString(R.string.extras_four)) { recordExtra(false, true, 0, 0, 4) } +
                Choice(getString(R.string.extras_six)) { recordExtra(false, true, 0, 0, 6) }
            Kind.BYE -> (1..4).map { n -> Choice(res.getQuantityString(R.plurals.extras_byes, n, n)) { recordExtra(false, false, n, 0, 0) } }
            Kind.LEG_BYE -> (1..4).map { n -> Choice(res.getQuantityString(R.plurals.extras_leg_byes, n, n)) { recordExtra(false, false, 0, n, 0) } }
        }
        val title = when (kind) {
            Kind.WIDE -> R.string.extras_wide_title
            Kind.NO_BALL -> R.string.extras_no_ball_title
            Kind.BYE -> R.string.extras_bye_title
            Kind.LEG_BYE -> R.string.extras_leg_bye_title
        }
        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setItems(choices.map { it.text }.toTypedArray()) { _, which -> choices[which].record(viewModel) }
            .setNegativeButton(R.string.cancel, null)
            .create()
    }

    companion object {
        const val TAG = "extras"
        private const val ARG_KIND = "kind"

        fun newInstance(kind: Kind) = ExtrasRunsDialog().apply { arguments = Bundle().apply { putString(ARG_KIND, kind.name) } }
    }
}
