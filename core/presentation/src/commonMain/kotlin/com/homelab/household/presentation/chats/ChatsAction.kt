package com.homelab.household.presentation.chats

/** What the member does on the Chats list. [ChatsViewModel.onAction] handles each. */
sealed interface ChatsAction {
    /** The words in the search field changed. */
    data class Search(
        val query: String,
    ) : ChatsAction

    /** Cancel beside the search field: the whole list again. */
    data object CancelSearch : ChatsAction

    /** A row tapped: that conversation opens. */
    data class Open(
        val sessionId: String,
    ) : ChatsAction

    /** "Start a chat" on the empty list. */
    data object NewChat : ChatsAction

    /** Try again, when the hub couldn't be reached. */
    data object Retry : ChatsAction

    /** Unlock on the secret chats bar: the secret chats PIN pad. */
    data object UnlockSecretChats : ChatsAction

    /** Lock now on the secret chats bar. */
    data object LockNow : ChatsAction
}
