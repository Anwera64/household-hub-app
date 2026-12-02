package com.homelab.household.presentation.firstrun

/** Where first run sends the user: home once the household exists, or to sign in. */
sealed interface FirstRunEvent {
    data object GoToHome : FirstRunEvent

    /** The hub was already set up, and the user chose to sign in instead. */
    data object SignIn : FirstRunEvent
}
