package com.devking.cricmvp.ui.home

import android.app.Dialog
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import com.devking.cricmvp.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/*
 * Home's two dialogs. They are DialogFragments (not bare AlertDialogs) so they survive rotation;
 * the match they're about travels in `arguments`, which Android saves and restores for us.
 * Material: a destructive action is named plainly ("Delete") and always has a safe way out.
 */

private const val ARG_ID = "matchId"
private const val ARG_TEAM_A = "teamA"
private const val ARG_TEAM_B = "teamB"

private fun MatchRow.toArgs() = Bundle().apply {
    putLong(ARG_ID, id)
    putString(ARG_TEAM_A, teamA)
    putString(ARG_TEAM_B, teamB)
}

/** Long-press on a match: confirm before deleting it and its ball-by-ball log. */
class DeleteMatchDialog : DialogFragment() {

    private val viewModel: HomeViewModel by viewModels({ requireParentFragment() }) { HomeViewModel.Factory }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = requireArguments()
        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_match_title)
            .setMessage(getString(R.string.delete_match_message, args.getString(ARG_TEAM_A), args.getString(ARG_TEAM_B)))
            .setPositiveButton(R.string.delete_match_confirm) { _, _ -> viewModel.delete(args.getLong(ARG_ID)) }
            .setNegativeButton(R.string.cancel, null)
            .create()
    }

    companion object {
        const val TAG = "delete_match"

        // KOTLIN NOTE - `apply { }` runs the block on the new object and returns that object.
        // Java: DeleteMatchDialog d = new DeleteMatchDialog(); d.setArguments(...); return d;
        fun newInstance(row: MatchRow) = DeleteMatchDialog().apply { arguments = row.toArgs() }
    }
}

/** "New match" while one is still going: offer to resume it instead. */
class FinishFirstDialog : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = requireArguments()
        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.finish_first_title)
            .setMessage(getString(R.string.finish_first_message, args.getString(ARG_TEAM_A), args.getString(ARG_TEAM_B)))
            .setPositiveButton(R.string.home_resume_action) { _, _ ->
                // KOTLIN NOTE - `as` is a cast (Java: (HomeFragment) parent). This dialog is only
                // ever shown by HomeFragment, from its childFragmentManager.
                (requireParentFragment() as HomeFragment).resume(args.getLong(ARG_ID))
            }
            .setNegativeButton(R.string.cancel, null)
            .create()
    }

    companion object {
        const val TAG = "finish_first"
        fun newInstance(row: MatchRow) = FinishFirstDialog().apply { arguments = row.toArgs() }
    }
}
