package com.homelab.household.presentation.calendarconnect

/** The ways out of the calendar connection screen. The screen turns each into navigation. */
sealed interface CalendarConnectEvent {
    /** The hub has reached the calendar and kept it. */
    data object Connected : CalendarConnectEvent

    data object Back : CalendarConnectEvent

    /** The provider's page on making an app password, opened outside the app. */
    data object OpenInstructions : CalendarConnectEvent
}
