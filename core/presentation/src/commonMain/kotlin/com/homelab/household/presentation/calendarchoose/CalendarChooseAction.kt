package com.homelab.household.presentation.calendarchoose

/** What the member does on the list of calendars. [CalendarChooseViewModel.onAction] handles each. */
sealed interface CalendarChooseAction {
    data object Back : CalendarChooseAction

    /** A calendar's switch, by its [key]: turned on if it was off, off if it was on. */
    data class Toggle(
        val key: String,
    ) : CalendarChooseAction

    /** Done: saves the switches if any changed, then leaves. */
    data object Done : CalendarChooseAction

    /** The account didn't answer: ask it again. */
    data object Retry : CalendarChooseAction
}
