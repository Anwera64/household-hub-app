package com.homelab.household.presentation.schedule

import com.homelab.household.domain.model.DeviceTimeZone
import com.homelab.household.domain.model.HouseholdEvent
import com.homelab.household.presentation.household.HouseholdPerson
import com.homelab.household.presentation.memories.LocalTime
import com.homelab.household.presentation.memories.civil
import com.homelab.household.presentation.memories.localTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

internal const val DAYS_IN_WEEK = 7
private const val SECONDS_PER_DAY = 86_400L
private val MIDNIGHT = LocalTime(hour = 0, minute = 0)

/**
 * The household's answers laid out on this phone's days. Days are counted from 1970-01-01, and
 * [today] is the one the first week starts on.
 */
@OptIn(ExperimentalTime::class)
internal class ScheduleWeeks(
    private val today: Long,
    private val people: List<HouseholdPerson>,
    private val timeZone: DeviceTimeZone,
) {
    /** The first day of the week at [position], where 0 is the week that starts today. */
    fun firstDayOf(position: Int): Long = today + position * DAYS_IN_WEEK

    fun week(
        position: Int,
        events: List<HouseholdEvent>,
        chosen: HouseholdPerson?,
    ): ScheduleWeek {
        val first = firstDayOf(position)
        val last = first + DAYS_IN_WEEK - 1
        val days =
            events
                .filter { event -> chosen == null || event.owners.any { it.memberId == chosen.id } }
                .flatMap { event -> daysOf(event, first..last).map { day -> day to event } }
                .groupBy({ it.first }, { it.second })
        if (days.isEmpty()) {
            return ScheduleWeek.Quiet(
                heading =
                    when (position) {
                        0 -> WeekHeading.ThisWeek
                        1 -> WeekHeading.NextWeek
                        else -> WeekHeading.Dates
                    },
                first = dateOf(first),
                last = dateOf(last),
                quietFor =
                    when {
                        chosen == null -> QuietFor.Anyone
                        chosen.isYou -> QuietFor.You
                        else -> QuietFor.Member(chosen.name)
                    },
            )
        }
        return ScheduleWeek.Days(
            days.entries.sortedBy { it.key }.map { (day, onThatDay) ->
                ScheduleDay(
                    heading = headingOf(day),
                    // On all day first, then by the clock; the hub's own order settles a tie.
                    rows =
                        onThatDay
                            .sortedBy { if (it.allDay) Long.MIN_VALUE else it.start.epochSeconds }
                            .map { rowOf(it, day) },
                )
            },
        )
    }

    fun headingOf(day: Long) =
        DayHeading(
            name =
                when (day) {
                    today -> DayName.Today
                    today + 1 -> DayName.Tomorrow
                    else -> DayName.Weekday
                },
            date = dateOf(day),
        )

    fun dateOf(day: Long): ScheduleDate =
        civil(Instant.fromEpochSeconds(day * SECONDS_PER_DAY), offsetSeconds = 0)
            .let { ScheduleDate(isoDay = it.isoDay, day = it.day, month = it.month) }

    /**
     * Which of the [week]'s days an event is on. All day, it is each date it covers, read in UTC as the
     * hub writes them. Otherwise it is the day it starts: one already under way when the first week
     * starts is on today, and in a later week it was shown by the week before.
     */
    private fun daysOf(
        event: HouseholdEvent,
        week: LongRange,
    ): Iterable<Long> {
        if (event.allDay) {
            val first = civil(event.start, offsetSeconds = 0).epochDay
            val last = maxOf(first, lastDayOf(event.end, offsetSeconds = 0))
            return maxOf(first, week.first)..minOf(last, week.last)
        }
        val start = localDayOf(event.start)
        val underWay =
            week.first == today && start < today && lastDayOf(event.end, timeZone.offsetSecondsAt(event.end)) >= today
        return listOfNotNull(if (underWay) today else start.takeIf { it in week })
    }

    /** The last day something ending at [end] is on: one that ends at midnight isn't on the day after. */
    private fun lastDayOf(
        end: Instant,
        offsetSeconds: Int,
    ): Long = civil(Instant.fromEpochSeconds(end.epochSeconds - 1), offsetSeconds).epochDay

    private fun localDayOf(at: Instant): Long = civil(at, timeZone.offsetSecondsAt(at)).epochDay

    private fun rowOf(
        event: HouseholdEvent,
        day: Long,
    ): ScheduleRow {
        // In the chips' order, whichever order the hub lists them in.
        val owners = people.filter { person -> event.owners.any { it.memberId == person.id } }
        return ScheduleRow(
            id = event.id,
            occurrenceStart = event.occurrenceStart,
            title = event.title,
            time =
                when {
                    event.allDay -> null
                    localDayOf(event.start) < day -> MIDNIGHT
                    else -> localTime(event.start, timeZone.offsetSecondsAt(event.start))
                },
            place = event.location,
            owners = owners.map { it.name },
            colours = owners.map { it.avatarColor },
        )
    }
}
