package com.homelab.household.presentation.calendarchoose

/** What the member does on the list of calendars. [CalendarChooseViewModel.onAction] handles each. */
sealed interface CalendarChooseAction {
    data object Back : CalendarChooseAction

    /** A calendar's switch, by its [key]: turned on if it was off, off (and private) if it was on. */
    data class Toggle(
        val key: String,
    ) : CalendarChooseAction

    /** A calendar that is on, by its [key], set Private or [shared] with the household. */
    data class SetShared(
        val key: String,
        val shared: Boolean,
    ) : CalendarChooseAction

    /** Done: saves the switches and the sharing if any changed, then leaves. */
    data object Done : CalendarChooseAction

    /** The account didn't answer: ask it again. */
    data object Retry : CalendarChooseAction
}
