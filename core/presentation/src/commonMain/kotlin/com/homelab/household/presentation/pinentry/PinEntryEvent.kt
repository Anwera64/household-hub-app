package com.homelab.household.presentation.pinentry

/** The ways out of the PIN pad, once each. */
sealed interface PinEntryEvent {
    /** The hub accepted the PIN. */
    data object SignedIn : PinEntryEvent

    data object Back : PinEntryEvent

    /** "Forgotten your PIN?" was tapped. */
    data object Forget : PinEntryEvent
}
