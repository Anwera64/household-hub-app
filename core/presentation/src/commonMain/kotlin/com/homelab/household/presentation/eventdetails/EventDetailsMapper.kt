package com.homelab.household.presentation.eventdetails

import com.homelab.household.domain.model.DeviceTimeZone
import com.homelab.household.domain.model.EventRepeat
import com.homelab.household.domain.model.HouseholdEvent
import com.homelab.household.domain.model.RepeatEvery
import com.homelab.household.presentation.household.HouseholdPerson
import com.homelab.household.presentation.memories.LocalEventTime
import com.homelab.household.presentation.memories.civil
import com.homelab.household.presentation.memories.localEventTime
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Makes an event's details for this phone: its own clock, and the names and colours of [people]. */
@OptIn(ExperimentalTime::class)
internal class EventDetailsMapper(
    private val people: List<HouseholdPerson>,
    private val timeZone: DeviceTimeZone,
) {
    fun toDetails(event: HouseholdEvent): EventDetails {
        val start = localEventTime(event.start, timeZone.offsetSecondsAt(event.start), event.allDay)
        return EventDetails(
            title = event.title,
            start = start,
            end = endOf(event, start),
            repeat = event.repeat?.let { repeatOf(it, start) },
            place = event.location,
            owners = people.filter { person -> event.owners.any { it.memberId == person.id } },
            calendars =
                event.owners
                    .sortedBy { owner -> people.indexOfFirst { it.id == owner.memberId } }
                    .map { it.calendarName }
                    .distinct(),
            notes = event.description?.trim()?.ifEmpty { null },
            change = changeOf(event),
        )
    }

    private fun endOf(
        event: HouseholdEvent,
        start: LocalEventTime,
    ): LocalEventTime? {
        if (event.end <= event.start) return null
        val lastMoment = event.end - 1.seconds
        val endsTheSameDay = dayOf(event, lastMoment) == dayOf(event, event.start)
        if (event.allDay) {
            return localEventTime(lastMoment, offsetSeconds = 0, allDay = true).takeUnless { endsTheSameDay }
        }
        val end = localEventTime(event.end, timeZone.offsetSecondsAt(event.end), allDay = false)
        return if (endsTheSameDay) start.copy(time = end.time) else end
    }

    /** All day, an event's dates are read in UTC, as the hub writes them. */
    private fun dayOf(
        event: HouseholdEvent,
        at: Instant,
    ): Long = civil(at, if (event.allDay) 0 else timeZone.offsetSecondsAt(at)).epochDay

    /** A weekly rule may leave its day out: it is then the day the event is on. */
    private fun repeatOf(
        rule: EventRepeat,
        start: LocalEventTime,
    ): EventRepeat =
        if (rule.every == RepeatEvery.Week && rule.weekdays.isEmpty()) {
            rule.copy(weekdays = listOf(start.isoDay - 1))
        } else {
            rule
        }

    private fun changeOf(event: HouseholdEvent): EventChange {
        val writers =
            people.filter { person -> event.owners.any { it.memberId == person.id && !it.readOnly } }
        return when {
            writers.any { it.isYou } -> EventChange.Allowed
            writers.isNotEmpty() -> EventChange.OnlyOwners(writers.map { it.name })
            else -> EventChange.ReadOnlyCalendar
        }
    }
}
