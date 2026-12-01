package com.homelab.household.presentation.pinforgot

/** The ways out of the forgotten-PIN screen. The screen turns each into navigation. */
sealed interface PinForgotEvent {
    /** On to typing the reset code. */
    data object HaveCode : PinForgotEvent

    data object Back : PinForgotEvent
}
