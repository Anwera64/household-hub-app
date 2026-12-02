package com.homelab.household.presentation.invitecode

/** What the person does on the invite-code screen. [InviteCodeViewModel.onAction] handles each. */
sealed interface InviteCodeAction {
    /** Whatever is in the boxes now, typed. */
    data class CodeChanged(
        val typed: String,
    ) : InviteCodeAction

    /** Paste, with what was on the clipboard: codes arrive over chat, so this is the common case. */
    data class Paste(
        val clipboard: String,
    ) : InviteCodeAction

    /** The primary button. */
    data object Continue : InviteCodeAction

    data object Back : InviteCodeAction
}
