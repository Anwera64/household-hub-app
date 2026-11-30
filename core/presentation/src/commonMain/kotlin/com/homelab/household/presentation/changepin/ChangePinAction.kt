package com.homelab.household.presentation.changepin

/** What the member does on Change PIN. [ChangePinViewModel.onAction] handles each. */
sealed interface ChangePinAction {
    /** The current PIN field changed. */
    data class CurrentChange(
        val pin: String,
    ) : ChangePinAction

    /** The new PIN field changed. */
    data class NewChange(
        val pin: String,
    ) : ChangePinAction

    /** The new PIN, typed again, changed. */
    data class AgainChange(
        val pin: String,
    ) : ChangePinAction

    /** The primary button. */
    data object Change : ChangePinAction

    data object Back : ChangePinAction
}
