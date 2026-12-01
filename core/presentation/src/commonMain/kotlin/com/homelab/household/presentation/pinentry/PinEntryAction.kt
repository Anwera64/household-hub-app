package com.homelab.household.presentation.pinentry

/** What the member does on the PIN pad. [PinEntryViewModel.onAction] handles each. */
sealed interface PinEntryAction {
    /** A digit key. The sixth digit sends the PIN; there is no submit button. */
    data class Digit(
        val digit: Char,
    ) : PinEntryAction

    /** The delete key: the last digit goes. */
    data object Delete : PinEntryAction

    /** Back, to "Who's here?". */
    data object Back : PinEntryAction

    /** "Forgotten your PIN?" */
    data object Forget : PinEntryAction
}
