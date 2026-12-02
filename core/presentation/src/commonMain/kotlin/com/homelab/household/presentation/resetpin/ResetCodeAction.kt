package com.homelab.household.presentation.resetpin

/** What someone does while typing a reset code. [ResetCodeViewModel.onAction] handles each. */
sealed interface ResetCodeAction {
    /** The code boxes changed, with what is in them now. */
    data class CodeChanged(
        val typed: String,
    ) : ResetCodeAction

    /** The primary button. It is never disabled, so tapping it early says what is missing. */
    data object Continue : ResetCodeAction

    data object Back : ResetCodeAction
}
