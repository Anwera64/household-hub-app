package com.homelab.household.presentation.eventdetails

import com.homelab.household.domain.model.EventRepeat
import com.homelab.household.presentation.household.HouseholdPerson
import com.homelab.household.presentation.memories.LocalEventTime

/**
 * One event, or one date of a repeating one, as its details sheet says it. What it has nothing to say
 * about is null, and its row is left out.
 */
data class EventDetails(
    val title: String,
    /** When it starts on this phone's clock. All day, it has no time. */
    val start: LocalEventTime,
    /**
     * When it ends, or its last day when it is on all day. Null when that adds nothing: one whole day,
     * or no length. One that ends at midnight ends on the day it was on, not on the next.
     */
    val end: LocalEventTime? = null,
    val repeat: EventRepeat? = null,
    val place: String? = null,
    /** Whose it is, in the order the household is listed. */
    val owners: List<HouseholdPerson>,
    /** The calendars it is on, each named once. */
    val calendars: List<String>,
    val notes: String? = null,
    val change: EventChange,
)

/** Whether you can change an event, and why not when you can't. */
sealed interface EventChange {
    /** It is on one of your own calendars, and that calendar takes changes. */
    data object Allowed : EventChange

    /** Only the people with these names have it on a calendar that takes changes. */
    data class OnlyOwners(
        val names: List<String>,
    ) : EventChange

    data object ReadOnlyCalendar : EventChange
}
