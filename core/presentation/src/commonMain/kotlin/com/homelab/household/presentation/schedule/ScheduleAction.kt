package com.homelab.household.presentation.schedule

import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** What a member can do on Schedule. */
sealed interface ScheduleAction {
    /** A chip: only this member's events, or everyone's when null. */
    data class ChooseMember(
        val memberId: String?,
    ) : ScheduleAction

    /** The end of the list was reached, or Try again was tapped on a next week that didn't load. */
    data object LoadNextWeek : ScheduleAction

    /** See which and Hide, on the notice about calendars that couldn't be read. */
    data object ToggleUnreadable : ScheduleAction

    data object Retry : ScheduleAction

    /** An event was tapped: this date of it, when it repeats. */
    @OptIn(ExperimentalTime::class)
    data class OpenEvent(
        val id: String,
        val occurrenceStart: Instant?,
    ) : ScheduleAction

    /** Edit, on the open event's details: the change is asked for in a new chat. */
    data object EditEvent : ScheduleAction

    data object CloseEvent : ScheduleAction

    data object ConnectCalendar : ScheduleAction

    data object OpenProfile : ScheduleAction
}
