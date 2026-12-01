package com.homelab.household.presentation.join

/** What the joiner does on the join form. [JoinViewModel.onAction] handles each. */
sealed interface JoinAction {
    /** The name field changed. */
    data class NameChanged(
        val name: String,
    ) : JoinAction

    /** The PIN field changed. */
    data class PinChanged(
        val pin: String,
    ) : JoinAction

    /** A colour swatch tapped. A colour somebody here already wears is ignored. */
    data class SelectColour(
        val colour: String,
    ) : JoinAction

    /** The primary button. It is never disabled, so tapping it early says what is missing. */
    data object Join : JoinAction
}
