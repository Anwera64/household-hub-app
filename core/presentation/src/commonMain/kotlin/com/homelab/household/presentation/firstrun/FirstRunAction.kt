package com.homelab.household.presentation.firstrun

/** What the first member does on the first-run form. [FirstRunViewModel.onAction] handles each. */
sealed interface FirstRunAction {
    /** The words in the name field changed. */
    data class NameChanged(
        val name: String,
    ) : FirstRunAction

    /** The PIN field changed. */
    data class PinChanged(
        val pin: String,
    ) : FirstRunAction

    /** A swatch picked, as its hex colour. */
    data class SelectColour(
        val colour: String,
    ) : FirstRunAction

    /** "Create household", which is never disabled. */
    data object Create : FirstRunAction

    /** "Sign in instead", offered when someone else set the hub up first. */
    data object SignInInstead : FirstRunAction
}
