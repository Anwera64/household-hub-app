package com.homelab.household.domain.repository

import com.homelab.household.domain.model.HouseholdEvents
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** The events on every calendar the household shares, and on the member's own. Read live, never kept. */
@OptIn(ExperimentalTime::class)
interface HouseholdEventsRepository {
    /** Everything on between [from] and [until], including what was already under way at [from]. */
    suspend fun getEvents(
        from: Instant,
        until: Instant,
    ): HouseholdEvents
}
