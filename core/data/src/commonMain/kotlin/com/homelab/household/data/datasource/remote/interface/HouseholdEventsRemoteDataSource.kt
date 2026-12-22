package com.homelab.household.data.datasource.remote.`interface`

import com.homelab.household.data.dto.HouseholdEventsDto
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** What the hub is asked about the household's events, apart from the member's own calendar connection. */
@OptIn(ExperimentalTime::class)
interface HouseholdEventsRemoteDataSource {
    suspend fun getHouseholdEvents(
        from: Instant,
        until: Instant,
    ): HouseholdEventsDto
}
