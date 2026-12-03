package com.homelab.household.presentation.resetpin

/** What the member does while choosing the PIN a reset code sets. [NewPinViewModel.onAction] handles each. */
sealed interface NewPinAction {
    /** The new PIN changed. */
    data class PinChanged(
        val pin: String,
    ) : NewPinAction

    /** The new PIN, typed again, changed. */
    data class AgainChanged(
        val again: String,
    ) : NewPinAction

    /** The primary button. It is never disabled, so tapping it early says what is missing. */
    data object SetPin : NewPinAction
}
