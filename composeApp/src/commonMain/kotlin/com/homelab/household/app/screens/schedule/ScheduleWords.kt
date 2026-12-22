package com.homelab.household.app.screens.schedule

import androidx.compose.runtime.Composable
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.schedule_all_day
import com.homelab.household.app.resources.schedule_both
import com.homelab.household.app.resources.schedule_date_long
import com.homelab.household.app.resources.schedule_date_long_same_month
import com.homelab.household.app.resources.schedule_date_short
import com.homelab.household.app.resources.schedule_date_short_weekday
import com.homelab.household.app.resources.schedule_dates_one_month
import com.homelab.household.app.resources.schedule_dates_two_months
import com.homelab.household.app.resources.schedule_place_and_owner
import com.homelab.household.app.resources.schedule_quiet_anyone
import com.homelab.household.app.resources.schedule_quiet_anyone_from_today
import com.homelab.household.app.resources.schedule_quiet_member
import com.homelab.household.app.resources.schedule_quiet_member_from_today
import com.homelab.household.app.resources.schedule_quiet_you
import com.homelab.household.app.resources.schedule_quiet_you_from_today
import com.homelab.household.app.screens.memories.MONTHS
import com.homelab.household.app.screens.memories.SHORT_MONTHS
import com.homelab.household.app.screens.memories.SHORT_WEEKDAYS
import com.homelab.household.app.screens.memories.WEEKDAYS
import com.homelab.household.app.screens.memories.clockWords
import com.homelab.household.presentation.schedule.QuietFor
import com.homelab.household.presentation.schedule.ScheduleDate
import com.homelab.household.presentation.schedule.ScheduleRow
import com.homelab.household.presentation.schedule.ScheduleWeek
import com.homelab.household.presentation.schedule.WeekHeading
import org.jetbrains.compose.resources.stringResource

/** "Monday" */
@Composable
internal fun weekdayWords(date: ScheduleDate): String = stringResource(WEEKDAYS[date.isoDay - 1])

/** "11 Jan" */
@Composable
internal fun shortDateWords(date: ScheduleDate): String =
    stringResource(Res.string.schedule_date_short, date.day, stringResource(SHORT_MONTHS[date.month - 1]))

/** "Thu 7 Jan" */
@Composable
internal fun shortWeekdayDateWords(date: ScheduleDate): String =
    stringResource(
        Res.string.schedule_date_short_weekday,
        stringResource(SHORT_WEEKDAYS[date.isoDay - 1]),
        date.day,
        stringResource(SHORT_MONTHS[date.month - 1]),
    )

/** "Wednesday 13 January" */
@Composable
internal fun longDateWords(date: ScheduleDate): String =
    stringResource(
        Res.string.schedule_date_long,
        weekdayWords(date),
        date.day,
        stringResource(MONTHS[date.month - 1]),
    )

/** "7–13 Jan", or "28 Jan – 3 Feb" for a week with two months in it. */
@Composable
internal fun datesWords(week: ScheduleWeek.Quiet): String {
    val first = stringResource(SHORT_MONTHS[week.first.month - 1])
    val last = stringResource(SHORT_MONTHS[week.last.month - 1])
    return if (week.first.month == week.last.month) {
        stringResource(Res.string.schedule_dates_one_month, week.first.day, week.last.day, last)
    } else {
        stringResource(Res.string.schedule_dates_two_months, week.first.day, first, week.last.day, last)
    }
}

/** "Nothing on for anyone from today to Wednesday 13 January." */
@Composable
internal fun quietWords(week: ScheduleWeek.Quiet): String {
    val last = longDateWords(week.last)
    if (week.heading == WeekHeading.ThisWeek) {
        return when (val who = week.quietFor) {
            QuietFor.Anyone -> stringResource(Res.string.schedule_quiet_anyone_from_today, last)
            QuietFor.You -> stringResource(Res.string.schedule_quiet_you_from_today, last)
            is QuietFor.Member -> stringResource(Res.string.schedule_quiet_member_from_today, who.name, last)
        }
    }
    // The month is said once when both ends are in it: "from Thursday 14 to Wednesday 20 January".
    val first =
        if (week.first.month == week.last.month) {
            stringResource(Res.string.schedule_date_long_same_month, weekdayWords(week.first), week.first.day)
        } else {
            longDateWords(week.first)
        }
    return when (val who = week.quietFor) {
        QuietFor.Anyone -> stringResource(Res.string.schedule_quiet_anyone, first, last)
        QuietFor.You -> stringResource(Res.string.schedule_quiet_you, first, last)
        is QuietFor.Member -> stringResource(Res.string.schedule_quiet_member, who.name, first, last)
    }
}

/** "18:00", or "All day". */
@Composable
internal fun timeWords(row: ScheduleRow): String =
    row.time?.let { clockWords(it) } ?: stringResource(Res.string.schedule_all_day)

/** "Hospital Clínic · Liam", "Home · both", or only whose it is when it has no place. */
@Composable
internal fun placeWords(row: ScheduleRow): String {
    val whose = if (row.owners.size == 2) stringResource(Res.string.schedule_both) else row.owners.joinToString(", ")
    val place = row.place ?: return whose
    return if (whose.isEmpty()) place else stringResource(Res.string.schedule_place_and_owner, place, whose)
}
