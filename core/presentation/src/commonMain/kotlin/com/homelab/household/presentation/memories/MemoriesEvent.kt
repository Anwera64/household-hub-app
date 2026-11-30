package com.homelab.household.presentation.memories

/** The ways out of the memory page. The screen turns each into navigation. */
sealed interface MemoriesEvent {
    data object Back : MemoriesEvent

    /** The band: Changes to check. */
    data object ChangesToCheck : MemoriesEvent
}
