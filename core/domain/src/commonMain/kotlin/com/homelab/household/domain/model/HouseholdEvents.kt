package com.homelab.household.domain.model

import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * What the household has on in a stretch of days: the [events] this member may see, how much each of
 * the [members] shares, and the calendars that couldn't be read ([unreadable]), whose events are
 * missing from [events].
 */
data class HouseholdEvents(
    val events: List<HouseholdEvent>,
    val members: List<MemberCalendars>,
    val unreadable: List<UnreadableCalendar>,
)

/**
 * One event, once, however many members have it: [owners] are all of them. An [allDay] event runs from
 * midnight UTC on its first date to midnight UTC on the day after its last, whatever the phone's zone.
 * For one date of a repeating event, [occurrenceStart] says which date it is.
 */
@OptIn(ExperimentalTime::class)
data class HouseholdEvent(
    val id: String,
    val title: String,
    val start: Instant,
    val end: Instant,
    val allDay: Boolean = false,
    val description: String? = null,
    val location: String? = null,
    val repeat: EventRepeat? = null,
    val occurrenceStart: Instant? = null,
    val owners: List<EventOwner> = emptyList(),
)

/** A member with the event on their calendar. [readOnly] when that calendar takes no changes. */
data class EventOwner(
    val memberId: String,
    val calendarName: String,
    val readOnly: Boolean,
)

/** How many [calendars] of a member's this one can see: 0 is a member who shares none. */
data class MemberCalendars(
    val memberId: String,
    val calendars: Int,
)

data class UnreadableCalendar(
    val memberId: String,
    val calendarName: String,
)
