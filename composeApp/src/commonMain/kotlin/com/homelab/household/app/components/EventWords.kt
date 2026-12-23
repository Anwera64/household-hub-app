package com.homelab.household.app.components

import androidx.compose.runtime.Composable
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.event_details_all_day
import com.homelab.household.app.resources.event_details_day_and_time
import com.homelab.household.app.resources.event_details_from_to
import com.homelab.household.app.resources.event_details_only_owner
import com.homelab.household.app.resources.event_details_only_owners
import com.homelab.household.app.resources.event_details_possessive
import com.homelab.household.app.resources.event_details_read_only
import com.homelab.household.app.resources.event_details_times
import com.homelab.household.app.resources.event_edit_message
import com.homelab.household.app.resources.event_edit_message_all_day
import com.homelab.household.app.resources.schedule_date_short_weekday
import com.homelab.household.app.util.SHORT_MONTHS
import com.homelab.household.app.util.SHORT_WEEKDAYS
import com.homelab.household.app.util.clockWords
import com.homelab.household.presentation.eventdetails.EventChange
import com.homelab.household.presentation.eventdetails.EventDetails
import com.homelab.household.presentation.memories.LocalEventTime
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** "Thu 7 Jan · 19:30–21:00", "Fri 8 Jan · all day", and both ends' dates when it is on for days. */
@Composable
internal fun whenWords(details: EventDetails): String {
    val start = details.start
    val end = details.end
    val from = start.time
    val to = end?.time
    return when {
        from == null -> {
            val first = dayWords(start)
            val last = end?.let { dayWords(it) }
            val days = last?.let { stringResource(Res.string.event_details_from_to, first, it) } ?: first
            stringResource(Res.string.event_details_all_day, days)
        }

        end == null || to == null -> {
            momentWords(start, clockWords(from))
        }

        end.day == start.day && end.month == start.month -> {
            momentWords(start, stringResource(Res.string.event_details_times, clockWords(from), clockWords(to)))
        }

        else -> {
            stringResource(
                Res.string.event_details_from_to,
                momentWords(start, clockWords(from)),
                momentWords(end, clockWords(to)),
            )
        }
    }
}

/** Why there is no Edit, or null when there is. */
@Composable
internal fun reasonWords(change: EventChange): String? =
    when (change) {
        EventChange.Allowed -> {
            null
        }

        EventChange.ReadOnlyCalendar -> {
            stringResource(Res.string.event_details_read_only)
        }

        is EventChange.OnlyOwners -> {
            if (change.names.size == 1) {
                stringResource(Res.string.event_details_only_owner, change.names.single())
            } else {
                val owners = change.names.map { stringResource(Res.string.event_details_possessive, it) }
                stringResource(Res.string.event_details_only_owners, listWords(owners))
            }
        }
    }

/** What Edit sends: "I want to change “Dinner together” on Thu 7 Jan at 19:30.", with no time when all day. */
internal suspend fun editEventMessage(
    title: String,
    start: LocalEventTime,
): String {
    val day =
        getString(
            Res.string.schedule_date_short_weekday,
            getString(SHORT_WEEKDAYS[start.isoDay - 1]),
            start.day,
            getString(SHORT_MONTHS[start.month - 1]),
        )
    return when (val time = start.time) {
        null -> getString(Res.string.event_edit_message_all_day, title, day)
        else -> getString(Res.string.event_edit_message, title, day, clockWords(time))
    }
}

@Composable
private fun momentWords(
    day: LocalEventTime,
    time: String,
): String = stringResource(Res.string.event_details_day_and_time, dayWords(day), time)

/** "Thu 7 Jan" */
@Composable
private fun dayWords(day: LocalEventTime): String =
    stringResource(
        Res.string.schedule_date_short_weekday,
        stringResource(SHORT_WEEKDAYS[day.isoDay - 1]),
        day.day,
        stringResource(SHORT_MONTHS[day.month - 1]),
    )
