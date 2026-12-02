package com.homelab.household.presentation.changepin

/** The ways out of Change PIN. The screen turns each into navigation. */
sealed interface ChangePinEvent {
    /** The hub took the new PIN: every other device has to sign in again. */
    data object Changed : ChangePinEvent

    data object Back : ChangePinEvent
}
