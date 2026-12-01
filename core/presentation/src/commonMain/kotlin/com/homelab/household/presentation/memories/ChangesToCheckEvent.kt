package com.homelab.household.presentation.memories

/** The way out of Changes to check. The screen turns it into navigation. */
sealed interface ChangesToCheckEvent {
    data object Back : ChangesToCheckEvent
}
