package com.homelab.household.presentation.removemember

/** What the member does on the remove screen. [RemoveMemberViewModel.onAction] handles each. */
sealed interface RemoveMemberAction {
    /** The name typed to confirm changed. */
    data class NameChanged(
        val name: String,
    ) : RemoveMemberAction

    /** The primary button: remove them. */
    data object Remove : RemoveMemberAction

    /** Back in the top bar, or "Keep": leave without removing anyone. */
    data object Back : RemoveMemberAction
}
