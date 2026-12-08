package com.homelab.household.presentation.pinforgot

/** What the member does on the forgotten-PIN screen. [PinForgotViewModel.onAction] handles each. */
sealed interface PinForgotAction {
    /** "I have a reset code". */
    data object HaveCode : PinForgotAction

    data object Back : PinForgotAction
}
