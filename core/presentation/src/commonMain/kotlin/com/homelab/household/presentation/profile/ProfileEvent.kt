package com.homelab.household.presentation.profile

/** The ways out of Profile. The screen turns each into navigation. */
sealed interface ProfileEvent {
    /** The phone has forgotten who was signed in. */
    data object SignedOut : ProfileEvent

    data object Back : ProfileEvent

    data object Members : ProfileEvent

    data object ChangePin : ProfileEvent

    data object Leave : ProfileEvent

    /** The calendar picker: connecting one replaces whatever is there. */
    data object ConnectCalendar : ProfileEvent

    data object ChooseCalendars : ProfileEvent

    data object CalendarSignInAgain : ProfileEvent

    data object WhenAgentsAct : ProfileEvent

    data object Memories : ProfileEvent

    /** The phone's own way to let the hub in at home: its prompt if it can still ask, else Settings. */
    data object FixLocalNetwork : ProfileEvent
}
