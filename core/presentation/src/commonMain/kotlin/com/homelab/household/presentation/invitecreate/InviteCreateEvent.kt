package com.homelab.household.presentation.invitecreate

/** One-shot messages from the invite screen's ViewModel. The screen carries each out. */
sealed interface InviteCreateEvent {
    data object Back : InviteCreateEvent

    /** Put [code] on the clipboard, for a code easier sent over chat than read across a room. */
    data class CopyCode(
        val code: String,
    ) : InviteCreateEvent
}
