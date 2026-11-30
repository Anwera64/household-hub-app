package com.homelab.household.presentation.members

/** The ways out of the members list. The screen turns each into navigation. */
sealed interface MembersEvent {
    data object Back : MembersEvent

    data object Invite : MembersEvent

    data class ResetPin(
        val row: MemberRow,
    ) : MembersEvent

    data class Remove(
        val row: MemberRow,
    ) : MembersEvent
}
