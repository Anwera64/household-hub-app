package com.homelab.household.presentation.members

/** What the person does on the members list. [MembersViewModel.onAction] handles each. */
sealed interface MembersAction {
    data object Back : MembersAction

    /** The admin's Invite, under the list. */
    data object Invite : MembersAction

    /** Reset PIN on another member's card: anyone may vouch for a forgotten PIN. */
    data class ResetPin(
        val row: MemberRow,
    ) : MembersAction

    /** The admin's Remove on another member's card. */
    data class Remove(
        val row: MemberRow,
    ) : MembersAction

    /** Try again after the hub didn't answer. */
    data object Retry : MembersAction
}
