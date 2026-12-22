package com.homelab.household.data.mapper

import com.homelab.household.data.dto.EventOwnerDto
import com.homelab.household.data.dto.HouseholdEventDto
import com.homelab.household.data.dto.HouseholdEventsDto
import com.homelab.household.data.dto.HouseholdMemberDto
import com.homelab.household.data.dto.RepeatDto
import com.homelab.household.data.dto.UnreadableCalendarDto
import com.homelab.household.domain.model.EventMoment
import com.homelab.household.domain.model.EventOwner
import com.homelab.household.domain.model.EventRepeat
import com.homelab.household.domain.model.MemberCalendars
import com.homelab.household.domain.model.RepeatEvery
import com.homelab.household.domain.model.UnreadableCalendar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** The household's events as the hub sends them, read into the phone's own. */
@OptIn(ExperimentalTime::class)
class HouseholdEventsDataMapperTest {
    private val dinner =
        HouseholdEventDto(
            id = "e-1",
            title = "Family dinner",
            startTime = "2027-01-07T19:00:00Z",
            endTime = "2027-01-07T20:30:00Z",
            location = "Home",
            owners = listOf(EventOwnerDto(memberId = "emma", calendarName = "Home", readOnly = false)),
        )

    private fun read(event: HouseholdEventDto) =
        HouseholdEventsDataMapper.toDomain(HouseholdEventsDto(events = listOf(event))).events.single()

    @Test
    fun `GIVEN the hub's answer with an event two members share WHEN it is read THEN the event has both owners`() {
        val shared =
            dinner.copy(
                owners = dinner.owners + EventOwnerDto(memberId = "liam", calendarName = "Family", readOnly = true),
            )

        assertEquals(
            listOf(
                EventOwner(memberId = "emma", calendarName = "Home", readOnly = false),
                EventOwner(memberId = "liam", calendarName = "Family", readOnly = true),
            ),
            read(shared).owners,
        )
    }

    @Test
    fun `GIVEN a repeating event WHEN it is read THEN it keeps its repeat and which date it is`() {
        val weekly =
            dinner.copy(
                repeat = RepeatDto(frequency = "weekly", interval = 2, days = listOf("TH"), until = "2027-03-25"),
                occurrenceStart = "2027-01-07T19:00:00Z",
            )

        val event = read(weekly)

        assertEquals(
            EventRepeat(
                every = RepeatEvery.Week,
                interval = 2,
                weekdays = listOf(3),
                until = EventMoment(2027, 3, 25),
            ),
            event.repeat,
        )
        assertEquals(Instant.parse("2027-01-07T19:00:00Z"), event.occurrenceStart)
    }

    @Test
    fun `GIVEN an event with a blank place WHEN it is read THEN it has no place`() {
        assertNull(read(dinner.copy(location = " ")).location)
    }

    @Test
    fun `GIVEN what each member shares WHEN it is read THEN the counts and the unread calendars are kept`() {
        val answer =
            HouseholdEventsDataMapper.toDomain(
                HouseholdEventsDto(
                    members = listOf(HouseholdMemberDto(memberId = "liam", calendars = 2)),
                    unreadable = listOf(UnreadableCalendarDto(memberId = "liam", calendarName = "Work")),
                ),
            )

        assertEquals(listOf(MemberCalendars(memberId = "liam", calendars = 2)), answer.members)
        assertEquals(listOf(UnreadableCalendar(memberId = "liam", calendarName = "Work")), answer.unreadable)
    }
}
