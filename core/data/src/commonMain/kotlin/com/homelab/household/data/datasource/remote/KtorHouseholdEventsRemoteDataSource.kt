package com.homelab.household.data.datasource.remote

import com.homelab.household.data.datasource.remote.`interface`.HouseholdEventsRemoteDataSource
import com.homelab.household.data.dto.HouseholdEventsDto
import com.homelab.household.data.network.ensureJsonSuccess
import com.homelab.household.data.network.reachingHub
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class KtorHouseholdEventsRemoteDataSource(
    private val client: HttpClient,
    private val baseUrl: String,
) : HouseholdEventsRemoteDataSource {
    override suspend fun getHouseholdEvents(
        from: Instant,
        until: Instant,
    ): HouseholdEventsDto =
        reachingHub {
            client
                .get("$baseUrl/api/v1/integrations/calendars/household/events") {
                    parameter("start_time", from.toString())
                    parameter("end_time", until.toString())
                    parameter("limit", MOST_EVENTS)
                }.ensureJsonSuccess()
                .body()
        }

    private companion object {
        /** The most the hub sends at once. */
        const val MOST_EVENTS = 200
    }
}
