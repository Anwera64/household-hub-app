package com.homelab.household.presentation.memories

/** The way out of "Remembered from this chat". The sheet hands it to the chat. */
sealed interface LookedOverEvent {
    data object AllMemories : LookedOverEvent
}
