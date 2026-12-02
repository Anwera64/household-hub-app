package com.homelab.household.presentation.removemember

/** The ways out of the remove screen. The screen turns each into navigation. */
sealed interface RemoveMemberEvent {
    /** They are gone. */
    data object Removed : RemoveMemberEvent

    /** Left without removing anyone. */
    data object Back : RemoveMemberEvent
}
