package com.devking.cricmvp.ui.scoring

import android.app.Dialog
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.devking.cricmvp.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/*
 * Small confirmation dialogs of the scoring screen. Each is a DialogFragment so it survives
 * rotation, and each talks to the ScoringFragment's ViewModel.
 * Material: dialogs only for decisions that need attention; destructive actions are named
 * plainly ("Abandon"), with a safe way out ("Keep scoring" / "Cancel").
 */

/** Base: gives each dialog the Fragment's ViewModel. */
abstract class ScoringDialog : DialogFragment() {
    protected val viewModel: ScoringViewModel by viewModels({ requireParentFragment() }) { ScoringViewModel.Factory }
}

/** Retire one of the two batters: hurt (may come back) or out (counts as a wicket). */
class RetireDialog : ScoringDialog() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val state = viewModel.uiState.value
        val atCrease = listOfNotNull(state.innings?.strikerId, state.innings?.nonStrikerId)
        // One row per batter per kind: "Rohit, retired hurt", "Rohit, retired out", ...
        val rows = atCrease.flatMap { id ->
            listOf(
                Triple(id, false, getString(R.string.retire_hurt_item, state.name(id))),
                Triple(id, true, getString(R.string.retire_out_item, state.name(id))),
            )
        }
        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.retire_title)
            .setItems(rows.map { it.third }.toTypedArray()) { _, which ->
                // KOTLIN NOTE - destructuring a Triple: its 1st, 2nd and 3rd values get names.
                val (id, out, _) = rows[which]
                viewModel.retire(id, out)
            }
            .setNegativeButton(R.string.cancel, null)
            .create()
    }

    companion object { const val TAG = "retire" }
}

class AbandonDialog : ScoringDialog() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog =
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.abandon_title)
            .setMessage(R.string.abandon_message)
            .setPositiveButton(R.string.abandon_confirm) { _, _ -> viewModel.abandon() }
            .setNegativeButton(R.string.keep_scoring, null)
            .create()

    companion object { const val TAG = "abandon" }
}

/** Shown on Back while a match is in progress: nothing is lost, it can be resumed from Home. */
class LeaveDialog : ScoringDialog() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog =
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.leave_title)
            .setMessage(R.string.leave_message)
            .setPositiveButton(R.string.leave_confirm) { _, _ -> requireParentFragment().findNavController().popBackStack() }
            .setNegativeButton(R.string.keep_scoring, null)
            .create()

    companion object { const val TAG = "leave" }
}

/** Undo on a finished match reopens it, so ask first (design doc, section 6). */
class UndoCompletedDialog : ScoringDialog() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog =
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.undo_completed_title)
            .setMessage(R.string.undo_completed_message)
            .setPositiveButton(R.string.undo_completed_confirm) { _, _ -> viewModel.undo() }
            .setNegativeButton(R.string.cancel, null)
            .create()

    companion object { const val TAG = "undoCompleted" }
}
