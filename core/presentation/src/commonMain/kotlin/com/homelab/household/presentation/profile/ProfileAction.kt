package com.homelab.household.presentation.profile

/** What the member does on Profile, or in its calendar sheet. [ProfileViewModel.onAction] handles each. */
sealed interface ProfileAction {
    data object Back : ProfileAction

    data object Members : ProfileAction

    data object ChangePin : ProfileAction

    /** "Delete my account": leaving the household. */
    data object Leave : ProfileAction

    data object SignOut : ProfileAction

    /** "Connect a calendar", or Change in the calendar sheet: a new one replaces whatever is there. */
    data object ConnectCalendar : ProfileAction

    /** "Choose calendars" in the calendar sheet. */
    data object ChooseCalendars : ProfileAction

    /** "Sign in again" on a calendar Google let go of. */
    data object CalendarSignInAgain : ProfileAction

    data object WhenAgentsAct : ProfileAction

    data object Memories : ProfileAction

    /** The "Local network access" row, shown while this phone blocks the hub at home. */
    data object LocalNetwork : ProfileAction

    /** The connected calendar's card or its options button: the calendar sheet opens. */
    data object OpenCalendarOptions : ProfileAction

    /** "Disconnect" in the calendar sheet: the same sheet asks first. */
    data object AskToDisconnectCalendar : ProfileAction

    /** "Disconnect" on that question. */
    data object DisconnectCalendar : ProfileAction

    /** "Keep it connected", or the sheet dismissed. */
    data object DismissCalendarOptions : ProfileAction
}
