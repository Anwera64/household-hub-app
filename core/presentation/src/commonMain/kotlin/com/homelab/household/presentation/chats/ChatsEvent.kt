package com.homelab.household.presentation.chats

/** The ways out of the Chats list. The screen turns each into navigation. */
sealed interface ChatsEvent {
    /** A conversation on the list. */
    data class Open(
        val sessionId: String,
    ) : ChatsEvent

    data object NewChat : ChatsEvent

    /** The secret chats PIN pad. */
    data object UnlockSecretChats : ChatsEvent
}
