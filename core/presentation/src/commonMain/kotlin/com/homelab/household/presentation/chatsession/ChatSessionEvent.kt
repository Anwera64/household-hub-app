package com.homelab.household.presentation.chatsession

/** The ways out of a chat. The screen turns each into navigation. */
sealed interface ChatSessionEvent {
    data object Back : ChatSessionEvent

    /** A fix card's Connect calendar. */
    data object ConnectCalendar : ChatSessionEvent

    /** "All memories" in the look-over sheet. */
    data object AllMemories : ChatSessionEvent

    /** The secret chats PIN pad, over the chat. [thenSend]: a send is held for the PIN. */
    data class UnlockSecretChats(
        val thenSend: Boolean,
    ) : ChatSessionEvent
}
