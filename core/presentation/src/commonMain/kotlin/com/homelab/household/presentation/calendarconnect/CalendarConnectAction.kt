package com.homelab.household.presentation.calendarconnect

/** What the member does on the calendar connection screen. [CalendarConnectViewModel.onAction] handles each. */
sealed interface CalendarConnectAction {
    data class AccountChanged(
        val account: String,
    ) : CalendarConnectAction

    data class PasswordChanged(
        val password: String,
    ) : CalendarConnectAction

    /** Only a server the member types: Apple's is preset. */
    data class ServerChanged(
        val server: String,
    ) : CalendarConnectAction

    /** The primary button: Connect, or Try again after a failure. */
    data object Connect : CalendarConnectAction

    /** After a refused password, the provider's steps to make an app password. */
    data object OpenInstructions : CalendarConnectAction

    data object Back : CalendarConnectAction
}
