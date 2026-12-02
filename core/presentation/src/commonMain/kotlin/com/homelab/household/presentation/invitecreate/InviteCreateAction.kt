package com.homelab.household.presentation.invitecreate

/** What the admin does on the invite screen. [InviteCreateViewModel.onAction] handles each. */
sealed interface InviteCreateAction {
    /** The name of whoever is joining changed. */
    data class NameChanged(
        val name: String,
    ) : InviteCreateAction

    /** The "joins as an admin" switch. */
    data class AdminChanged(
        val isAdmin: Boolean,
    ) : InviteCreateAction

    /** The primary button, before there is a code. */
    data object Create : InviteCreateAction

    /** "New code", beside the code on screen. */
    data object NewCode : InviteCreateAction

    /** Copy, beside the code on screen. */
    data object Copy : InviteCreateAction

    data object Back : InviteCreateAction
}
