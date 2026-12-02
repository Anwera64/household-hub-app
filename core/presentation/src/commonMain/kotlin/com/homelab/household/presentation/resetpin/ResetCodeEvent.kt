package com.homelab.household.presentation.resetpin

/** The ways out of typing a reset code. The screen turns each into navigation. */
sealed interface ResetCodeEvent {
    data object Back : ResetCodeEvent

    /** What happens once six characters are in: choosing the PIN they unlock. */
    data class GoToNewPin(
        val code: String,
    ) : ResetCodeEvent
}
