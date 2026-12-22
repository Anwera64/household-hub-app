package com.homelab.household.data.repository

import com.homelab.household.data.datasource.remote.`interface`.HouseholdEventsRemoteDataSource
import com.homelab.household.data.mapper.HouseholdEventsDataMapper
import com.homelab.household.domain.model.HouseholdEvents
import com.homelab.household.domain.repository.HouseholdEventsRepository
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class HouseholdEventsRepositoryImpl(
    private val remote: HouseholdEventsRemoteDataSource,
) : HouseholdEventsRepository {
    override suspend fun getEvents(
        from: Instant,
        until: Instant,
    ): HouseholdEvents = HouseholdEventsDataMapper.toDomain(remote.getHouseholdEvents(from, until))
}
