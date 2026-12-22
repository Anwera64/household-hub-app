package com.homelab.household.presentation.schedule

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

    data object ConnectCalendar : ScheduleAction

    data object OpenProfile : ScheduleAction
}
