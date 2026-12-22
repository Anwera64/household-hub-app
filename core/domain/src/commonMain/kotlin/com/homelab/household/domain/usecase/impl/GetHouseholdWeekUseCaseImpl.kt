package com.homelab.household.domain.usecase.impl

import com.homelab.household.domain.model.DeviceTimeZone
import com.homelab.household.domain.model.EventDate
import com.homelab.household.domain.model.HouseholdEvents
import com.homelab.household.domain.repository.HouseholdEventsRepository
import com.homelab.household.domain.usecase.GetHouseholdWeekUseCase
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class GetHouseholdWeekUseCaseImpl(
    private val repository: HouseholdEventsRepository,
    private val timeZone: DeviceTimeZone,
) : GetHouseholdWeekUseCase {
    override suspend operator fun invoke(firstDay: EventDate): HouseholdEvents {
        val first = firstDay.toEpochDay()
        return repository.getEvents(from = startOf(first), until = startOf(first + DAYS_IN_WEEK))
    }

    /**
     * When [epochDay] starts on this phone. The offset is the one in force at that midnight, so a week
     * the clocks change in still ends when its last day does.
     */
    private fun startOf(epochDay: Long): Instant {
        val midnight = epochDay * SECONDS_PER_DAY
        val guess = midnight - offsetAt(midnight)
        val start = midnight - offsetAt(guess)
        // Clocks that go forward at midnight skip it: the day starts at the change, the later of the two.
        val skipped = midnight - offsetAt(start) != start
        return Instant.fromEpochSeconds(if (skipped) maxOf(guess, start) else start)
    }

    private fun offsetAt(epochSeconds: Long): Int = timeZone.offsetSecondsAt(Instant.fromEpochSeconds(epochSeconds))

    private companion object {
        const val DAYS_IN_WEEK = 7
        const val SECONDS_PER_DAY = 86_400L
    }
}
