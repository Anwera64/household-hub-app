package com.homelab.household.presentation.eventdetails

import com.homelab.household.domain.model.EventMoment
import com.homelab.household.domain.model.EventOwner
import com.homelab.household.domain.model.EventRepeat
import com.homelab.household.domain.model.HouseholdEvent
import com.homelab.household.domain.model.RepeatEvery
import com.homelab.household.presentation.household.HouseholdPerson
import com.homelab.household.presentation.memories.LocalEventTime
import com.homelab.household.presentation.memories.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** An event's details as Emma's phone says them, in a zone an hour ahead of UTC. */
@OptIn(ExperimentalTime::class)
class EventDetailsMapperTest {
    private val emma = HouseholdPerson(id = "emma", name = "Emma", avatarColor = "#3C6E4E", isYou = true)
    private val liam = HouseholdPerson(id = "liam", name = "Liam", avatarColor = "#C05638")
    private val marta = HouseholdPerson(id = "marta", name = "Marta", avatarColor = "#33658A")

    private fun on(
        person: HouseholdPerson,
        calendar: String = "Family",
        readOnly: Boolean = false,
    ) = EventOwner(memberId = person.id, calendarName = calendar, readOnly = readOnly)

    /** Dinner on Thursday 7 January, 19:30 to 21:00 on this phone. */
    private fun dinner(
        vararg owners: EventOwner = arrayOf(on(emma)),
        start: String = "2027-01-07T18:30:00Z",
        end: String = "2027-01-07T20:00:00Z",
        allDay: Boolean = false,
        repeat: EventRepeat? = null,
        place: String? = null,
        notes: String? = null,
    ) = HouseholdEvent(
        id = "dinner",
        title = "Dinner together",
        start = Instant.parse(start),
        end = Instant.parse(end),
        allDay = allDay,
        description = notes,
        location = place,
        repeat = repeat,
        owners = owners.toList(),
    )

    private fun detailsOf(event: HouseholdEvent): EventDetails =
        EventDetailsMapper(people = listOf(emma, liam, marta), timeZone = { ONE_HOUR }).toDetails(event)

    @Test
    fun `GIVEN an event two members share WHEN its details are made THEN both are named as whose it is`() {
        val details = detailsOf(dinner(on(liam), on(emma)))

        assertEquals(listOf(emma, liam), details.owners)
        assertEquals(listOf("Family"), details.calendars)
    }

    @Test
    fun `GIVEN an event two members keep on different calendars WHEN its details are made THEN both calendars are named`() {
        val details = detailsOf(dinner(on(liam, calendar = "Work"), on(emma, calendar = "Home")))

        assertEquals(listOf("Home", "Work"), details.calendars)
    }

    @Test
    fun `GIVEN an evening event WHEN its details are made THEN it says the day and from when to when`() {
        val details = detailsOf(dinner())

        assertEquals(thursday(LocalTime(19, 30)), details.start)
        assertEquals(thursday(LocalTime(21, 0)), details.end)
    }

    @Test
    fun `GIVEN an event with no length WHEN its details are made THEN it only says when it starts`() {
        assertNull(detailsOf(dinner(end = "2027-01-07T18:30:00Z")).end)
    }

    @Test
    fun `GIVEN an event that ends at midnight WHEN its details are made THEN it ends on the day it started`() {
        assertEquals(thursday(LocalTime(0, 0)), detailsOf(dinner(end = "2027-01-07T23:00:00Z")).end)
    }

    @Test
    fun `GIVEN an event that runs past midnight WHEN its details are made THEN it ends on the next day`() {
        assertEquals(
            LocalEventTime(isoDay = 5, day = 8, month = 1, time = LocalTime(2, 0)),
            detailsOf(dinner(end = "2027-01-08T01:00:00Z")).end,
        )
    }

    @Test
    fun `GIVEN a weekly event on Thursdays WHEN its details are made THEN it says it repeats every Thursday`() {
        val everyThursday = EventRepeat(RepeatEvery.Week, weekdays = listOf(3))

        assertEquals(everyThursday, detailsOf(dinner(repeat = everyThursday)).repeat)
    }

    @Test
    fun `GIVEN a weekly event that names no day WHEN its details are made THEN it repeats on the day it is on`() {
        assertEquals(
            EventRepeat(RepeatEvery.Week, weekdays = listOf(3)),
            detailsOf(dinner(repeat = EventRepeat(RepeatEvery.Week))).repeat,
        )
    }

    @Test
    fun `GIVEN a daily event with a last day WHEN its details are made THEN it says every day until then`() {
        val daily = EventRepeat(RepeatEvery.Day, until = EventMoment(2027, 1, 30))

        assertEquals(daily, detailsOf(dinner(repeat = daily)).repeat)
    }

    @Test
    fun `GIVEN an all-day event WHEN its details are made THEN it says all day`() {
        val details = detailsOf(dinner(start = "2027-01-07T00:00:00Z", end = "2027-01-08T00:00:00Z", allDay = true))

        assertEquals(thursday(time = null), details.start)
        assertNull(details.end)
    }

    @Test
    fun `GIVEN an all-day event over three days WHEN its details are made THEN it says the last of them`() {
        val details = detailsOf(dinner(start = "2027-01-07T00:00:00Z", end = "2027-01-10T00:00:00Z", allDay = true))

        assertEquals(LocalEventTime(isoDay = 6, day = 9, month = 1, time = null), details.end)
    }

    @Test
    fun `GIVEN an event with a place and notes WHEN its details are made THEN both are there`() {
        val details = detailsOf(dinner(place = "Home", notes = "Liam brings the bread.\n"))

        assertEquals("Home", details.place)
        assertEquals("Liam brings the bread.", details.notes)
    }

    @Test
    fun `GIVEN an event without a place or notes WHEN its details are made THEN neither is there`() {
        val details = detailsOf(dinner())

        assertNull(details.place)
        assertNull(details.notes)
    }

    @Test
    fun `GIVEN an event on a calendar of yours you can write to WHEN its details are made THEN you can edit it`() {
        assertEquals(EventChange.Allowed, detailsOf(dinner(on(emma), on(liam, readOnly = true))).change)
    }

    @Test
    fun `GIVEN an event only on Liam's calendar WHEN its details are made THEN it says only Liam can change it`() {
        assertEquals(EventChange.OnlyOwners(listOf("Liam")), detailsOf(dinner(on(liam))).change)
    }

    @Test
    fun `GIVEN an event on Liam's and Marta's calendars WHEN its details are made THEN it says only they can change it`() {
        assertEquals(EventChange.OnlyOwners(listOf("Liam", "Marta")), detailsOf(dinner(on(marta), on(liam))).change)
    }

    @Test
    fun `GIVEN an event on a read-only calendar WHEN its details are made THEN it says the calendar is read only`() {
        assertEquals(EventChange.ReadOnlyCalendar, detailsOf(dinner(on(emma, readOnly = true))).change)
    }

    @Test
    fun `GIVEN an event you and Liam share that only Liam can write to WHEN its details are made THEN it says only Liam can change it`() {
        assertEquals(
            EventChange.OnlyOwners(listOf("Liam")),
            detailsOf(dinner(on(emma, readOnly = true), on(liam))).change,
        )
    }

    private fun thursday(time: LocalTime?) = LocalEventTime(isoDay = 4, day = 7, month = 1, time = time)

    private companion object {
        const val ONE_HOUR = 3_600
    }
}
