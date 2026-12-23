package com.homelab.household.app.testing

import com.homelab.household.domain.model.EventDate
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * The hub as Schedule needs it: Emma, signed in, and Liam, what each shares, and what is on. Events
 * are put on days counted from today, which is whatever day the first week it is asked for starts on.
 */
@OptIn(ExperimentalTime::class)
class FakeScheduleHub {
    private class Event(
        val owners: List<String>,
        val title: String,
        val day: Int,
        val hour: Int?,
        val place: String?,
        val notes: String?,
        val repeat: String?,
    )

    private val events = mutableListOf<Event>()
    private val calendars = linkedMapOf(EMMA to 2, LIAM to 2)
    private var unread = emptyList<Pair<String, String>>()
    private var connected = true
    private var offline = false
    private var today: Instant? = null

    /** [hour] is on the phone's clock, and null for an event that is on all day. */
    fun hasOn(
        owner: String,
        title: String,
        day: Int,
        hour: Int? = 18,
        place: String? = null,
        alsoOf: String? = null,
        notes: String? = null,
        weekly: Boolean = false,
    ) {
        val repeat = if (weekly) """{"frequency":"weekly","interval":1}""" else null
        events += Event(listOfNotNull(owner, alsoOf), title, day, hour, place, notes, repeat)
    }

    /** As an approved change in a chat does it. [title] stays on its day. */
    fun moves(
        title: String,
        toHour: Int,
    ) {
        val position = events.indexOfFirst { it.title == title }
        val event = events[position]
        events[position] =
            Event(event.owners, title, event.day, toHour, event.place, event.notes, event.repeat)
    }

    fun removes(title: String) {
        events.removeAll { it.title == title }
    }

    /** The date [day] days from today, once the first week has been asked for. */
    fun dateOf(day: Int): EventDate =
        EventDate.fromEpochDay((today!! + day.days + 12.hours).epochSeconds / 1.days.inWholeSeconds)

    fun shares(
        member: String,
        calendars: Int,
    ) {
        this.calendars[member] = calendars
    }

    /** Each is a member and the name of one of their calendars. */
    fun cannotRead(vararg calendars: Pair<String, String>) {
        unread = calendars.toList()
    }

    fun hasNoCalendarOfEmmas() {
        connected = false
    }

    fun connectsEmmas() {
        connected = true
    }

    fun goesOffline() {
        offline = true
    }

    fun comesBack() {
        offline = false
    }

    val engine: HttpClientEngine =
        MockEngine { request ->
            if (offline) return@MockEngine respond("", HttpStatusCode.ServiceUnavailable)
            when (request.url.encodedPath) {
                "/api/v1/auth/me" -> {
                    json(member(EMMA, "Emma", "#3C6E4E"))
                }

                "/api/v1/users" -> {
                    json("[${member(EMMA, "Emma", "#3C6E4E")},${member(LIAM, "Liam", "#C05638")}]")
                }

                "/api/v1/integrations/calendars/me" -> {
                    if (connected) {
                        json(
                            """{"id":"c-1","provider":"apple_icloud","url":"https://caldav.icloud.com",
                            "username":"emma@icloud.com"}""",
                        )
                    } else {
                        json("""{"detail":"No calendar configured."}""", HttpStatusCode.NotFound)
                    }
                }

                "/api/v1/integrations/calendars/household/events" -> {
                    val from = Instant.parse(request.url.parameters["start_time"]!!)
                    val until = Instant.parse(request.url.parameters["end_time"]!!)
                    json(answer(from, until))
                }

                else -> {
                    json("[]")
                }
            }
        }

    private fun answer(
        from: Instant,
        until: Instant,
    ): String {
        val first = today ?: from.also { today = it }
        val on =
            events
                .map { it to first + it.day.days + (it.hour ?: 0).hours }
                .filter { (_, start) -> start >= from && start < until }
                .joinToString { (event, start) -> eventJson(event, start) }
        val members = calendars.entries.joinToString { """{"member_id":"${it.key}","calendars":${it.value}}""" }
        val unreadable =
            unread.joinToString { (member, name) -> """{"member_id":"$member","calendar_name":"$name"}""" }
        return """{"events":[$on],"members":[$members],"unreadable":[$unreadable]}"""
    }

    private fun eventJson(
        event: Event,
        start: Instant,
    ): String {
        // The hub writes a whole day as midnight UTC on its date; noon is on that date in any zone near enough.
        val allDay = event.hour == null
        val date = (start + 12.hours).toString().substringBefore('T')
        val starts = if (allDay) "${date}T00:00:00Z" else start.toString()
        val ends = if (allDay) (Instant.parse(starts) + 1.days).toString() else (start + 1.hours).toString()
        val owners =
            event.owners.joinToString { """{"member_id":"$it","calendar_name":"Home","read_only":false}""" }
        val place = event.place?.let { "\"$it\"" }
        val notes = event.notes?.let { "\"${it.replace("\n", "\\n")}\"" }
        return """{"id":"${event.title}","title":"${event.title}","start_time":"$starts","end_time":"$ends",
            "location":$place,"description":$notes,"repeat":${event.repeat},"is_all_day":$allDay,"owners":[$owners]}"""
    }

    private fun member(
        id: String,
        name: String,
        colour: String,
    ) = """{"id":"$id","full_name":"$name","avatar_color":"$colour","is_admin":false,"is_active":true,
        "created_at":"2026-09-16T00:00:00Z"}"""

    private fun MockRequestHandleScope.json(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ): HttpResponseData =
        respond(body, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))

    companion object {
        const val EMMA = "emma"
        const val LIAM = "liam"
    }
}
