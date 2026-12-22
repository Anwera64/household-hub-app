package com.homelab.household.data.datasource.remote

import com.homelab.household.data.di.DEFAULT_BASE_URL
import com.homelab.household.domain.exception.ServerOfflineException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.errors.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** The wire for the household's events: one window, every member's shared calendars. */
@OptIn(ExperimentalTime::class)
class KtorHouseholdEventsRemoteDataSourceTest {
    private val from = Instant.parse("2027-01-06T23:00:00Z")
    private val until = Instant.parse("2027-01-13T23:00:00Z")

    private fun dataSource(engine: MockEngine) =
        KtorHouseholdEventsRemoteDataSource(
            client = HttpClient(engine) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } },
            baseUrl = DEFAULT_BASE_URL,
        )

    @Test
    fun `GIVEN a week WHEN it is asked for THEN the path and the window are sent as the hub expects`() =
        runTest {
            var asked: Url? = null
            val engine =
                MockEngine { request ->
                    asked = request.url
                    respond(ANSWER, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                }

            val answer = dataSource(engine).getHouseholdEvents(from, until)

            assertEquals("/api/v1/integrations/calendars/household/events", asked?.encodedPath)
            assertEquals("2027-01-06T23:00:00Z", asked?.parameters?.get("start_time"))
            assertEquals("2027-01-13T23:00:00Z", asked?.parameters?.get("end_time"))
            assertEquals("200", asked?.parameters?.get("limit"))
            assertEquals("Swimming", answer.events.single().title)
            assertEquals(listOf("TH"), answer.events.single().repeat?.days)
            assertEquals(2, answer.members.single().calendars)
            assertEquals("Work", answer.unreadable.single().calendarName)
        }

    @Test
    fun `GIVEN the hub cannot be reached WHEN a week is asked for THEN it is reported as offline`() =
        runTest {
            val engine = MockEngine { throw IOException("Connection refused") }

            assertFailsWith<ServerOfflineException> { dataSource(engine).getHouseholdEvents(from, until) }
        }

    private companion object {
        const val ANSWER = """{
            "events": [{
                "id": "e-1",
                "title": "Swimming",
                "start_time": "2027-01-07T17:00:00Z",
                "end_time": "2027-01-07T18:00:00Z",
                "description": null,
                "location": "Pool",
                "is_all_day": false,
                "repeat": {"frequency": "weekly", "interval": 1, "days": ["TH"], "until": null, "count": null},
                "occurrence_start": "2027-01-07T17:00:00Z",
                "owners": [{"member_id": "liam", "calendar_name": "Home", "read_only": false}]
            }],
            "members": [{"member_id": "liam", "calendars": 2}],
            "unreadable": [{"member_id": "liam", "calendar_name": "Work"}]
        }"""
    }
}
