package com.homelab.household.app.screens.memories

import androidx.compose.runtime.Composable
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.memories_age_last_week
import com.homelab.household.app.resources.memories_age_month_year
import com.homelab.household.app.resources.memories_age_today
import com.homelab.household.app.resources.memories_age_yesterday
import com.homelab.household.app.resources.memories_event_day
import com.homelab.household.app.resources.memories_event_timed
import com.homelab.household.app.util.MONTHS
import com.homelab.household.app.util.SHORT_MONTHS
import com.homelab.household.app.util.SHORT_WEEKDAYS
import com.homelab.household.app.util.WEEKDAYS
import com.homelab.household.app.util.clockWords
import com.homelab.household.presentation.memories.LocalEventTime
import com.homelab.household.presentation.memories.MemoryAge
import org.jetbrains.compose.resources.stringResource

/** A memory's age as the page says it: "today", "Tuesday", "March", "March 2025". */
@Composable
internal fun ageWords(age: MemoryAge): String =
    when (age) {
        MemoryAge.Today -> stringResource(Res.string.memories_age_today)

        MemoryAge.Yesterday -> stringResource(Res.string.memories_age_yesterday)

        is MemoryAge.Weekday -> stringResource(WEEKDAYS[age.isoDay - 1])

        MemoryAge.LastWeek -> stringResource(Res.string.memories_age_last_week)

        is MemoryAge.Month -> stringResource(MONTHS[age.month - 1])

        is MemoryAge.MonthYear -> stringResource(
            Res.string.memories_age_month_year,
            stringResource(MONTHS[age.month - 1]),
            age.year,
        )
    }

/**
 * What a memory says on this phone (memory spec §7): its own words, or, once the hub rebuilt it
 * from its event, the event's title with the time in this phone's zone: "Dinner together on Monday
 * 19 October, 19:30."
 */
@Composable
internal fun memorySentence(
    content: String,
    eventTime: LocalEventTime?,
): String {
    eventTime ?: return content
    val title = content.trim().trimEnd('.')
    val weekday = stringResource(WEEKDAYS[eventTime.isoDay - 1])
    val month = stringResource(MONTHS[eventTime.month - 1])
    return when (val time = eventTime.time) {
        null -> stringResource(Res.string.memories_event_day, title, weekday, eventTime.day, month)
        else -> stringResource(Res.string.memories_event_timed, title, weekday, eventTime.day, month, clockWords(time))
    }
}

/** "Sat 20:00" in the moved line, or "Sat 24 Oct" for a day. */
@Composable
internal fun wasWords(at: LocalEventTime): String {
    val weekday = stringResource(SHORT_WEEKDAYS[at.isoDay - 1])
    return when (val time = at.time) {
        null -> "$weekday ${at.day} ${stringResource(SHORT_MONTHS[at.month - 1])}"
        else -> "$weekday ${clockWords(time)}"
    }
}
