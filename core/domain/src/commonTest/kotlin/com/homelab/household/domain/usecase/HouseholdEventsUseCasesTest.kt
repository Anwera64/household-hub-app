package com.homelab.household.domain.usecase

import com.homelab.household.domain.model.DeviceTimeZone
import com.homelab.household.domain.model.EventDate
import com.homelab.household.domain.model.HouseholdEvents
import com.homelab.household.domain.repository.HouseholdEventsRepository
import com.homelab.household.domain.usecase.impl.GetHouseholdWeekUseCaseImpl
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** The household's week: seven of the phone's own days, whatever its clock does in between. */
@OptIn(ExperimentalTime::class)
class HouseholdEventsUseCasesTest {
    private val repository = mock<HouseholdEventsRepository>()
    private val nothingOn = HouseholdEvents(events = emptyList(), members = emptyList(), unreadable = emptyList())

    @Test
    fun `GIVEN a first day WHEN its week is asked for THEN the hub is asked from that day's start to the start of the day after the seventh`() =
        runTest {
            everySuspend { repository.getEvents(any(), any()) } returns nothingOn

            val week = GetHouseholdWeekUseCaseImpl(repository) { ONE_HOUR }(EventDate(2027, 1, 7))

            assertEquals(nothingOn, week)
            verifySuspend {
                repository.getEvents(
                    from = Instant.parse("2027-01-06T23:00:00Z"),
                    until = Instant.parse("2027-01-13T23:00:00Z"),
                )
            }
        }

    @Test
    fun `GIVEN clocks going forward midweek WHEN the week is asked for THEN each end is midnight by the clock of its own day`() =
        runTest {
            everySuspend { repository.getEvents(any(), any()) } returns nothingOn
            val change = Instant.parse("2027-03-28T01:00:00Z")
            val madrid = DeviceTimeZone { if (it < change) ONE_HOUR else 2 * ONE_HOUR }

            GetHouseholdWeekUseCaseImpl(repository, madrid)(EventDate(2027, 3, 25))

            verifySuspend {
                repository.getEvents(
                    from = Instant.parse("2027-03-24T23:00:00Z"),
                    until = Instant.parse("2027-03-31T22:00:00Z"),
                )
            }
        }

    @Test
    fun `GIVEN a day whose midnight the clocks skip WHEN its week is asked for THEN it starts when the day does`() =
        runTest {
            everySuspend { repository.getEvents(any(), any()) } returns nothingOn
            val change = Instant.parse("2027-03-27T22:00:00Z")
            val beirut = DeviceTimeZone { if (it < change) 2 * ONE_HOUR else 3 * ONE_HOUR }

            GetHouseholdWeekUseCaseImpl(repository, beirut)(EventDate(2027, 3, 28))

            verifySuspend { repository.getEvents(from = change, until = Instant.parse("2027-04-03T21:00:00Z")) }
        }

    private companion object {
        const val ONE_HOUR = 3_600
    }
}
