package com.homelab.household.presentation.whenagentsact

/** The way out of "When agents act". The screen turns it into navigation. */
sealed interface WhenAgentsActEvent {
    data object Back : WhenAgentsActEvent
}
