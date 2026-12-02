package com.homelab.household.presentation.secretunlock

/** What the member does on the secret chats PIN pad. [SecretUnlockViewModel.onAction] handles each. */
sealed interface SecretUnlockAction {
    /** A digit tapped on the pad. */
    data class Digit(
        val digit: Char,
    ) : SecretUnlockAction

    /** The pad's delete: takes the last digit off. */
    data object Delete : SecretUnlockAction

    /** The top bar's back: leaves the pad without unlocking. */
    data object Back : SecretUnlockAction
}
