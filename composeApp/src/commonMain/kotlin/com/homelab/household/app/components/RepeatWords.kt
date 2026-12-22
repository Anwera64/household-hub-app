package com.homelab.household.app.components

import androidx.compose.runtime.Composable
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.tool_card_repeat_and
import com.homelab.household.app.resources.tool_card_repeat_day
import com.homelab.household.app.resources.tool_card_repeat_days
import com.homelab.household.app.resources.tool_card_repeat_month
import com.homelab.household.app.resources.tool_card_repeat_months
import com.homelab.household.app.resources.tool_card_repeat_times
import com.homelab.household.app.resources.tool_card_repeat_until
import com.homelab.household.app.resources.tool_card_repeat_week
import com.homelab.household.app.resources.tool_card_repeat_week_on
import com.homelab.household.app.resources.tool_card_repeat_weeks
import com.homelab.household.app.resources.tool_card_repeat_weeks_on
import com.homelab.household.app.resources.tool_card_repeat_year
import com.homelab.household.app.resources.tool_card_repeat_years
import com.homelab.household.domain.model.EventRepeat
import com.homelab.household.domain.model.RepeatEvery
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** "Every Tue and Thu until 24 Dec": a rule in words, with the day and month names it is given. */
@Composable
internal fun repeatWords(
    repeat: EventRepeat,
    weekdays: List<StringResource>,
    months: List<StringResource>,
): String {
    val often = oftenWords(repeat, weekdays)
    val until = repeat.until
    val count = repeat.count
    return when {
        until != null -> {
            val month = stringResource(months[until.month - 1])
            stringResource(Res.string.tool_card_repeat_until, often, until.day, month)
        }

        count != null -> {
            stringResource(Res.string.tool_card_repeat_times, often, count)
        }

        else -> {
            often
        }
    }
}

/** "Every day", "Every 2 weeks on Mon and Fri": how often, without when it ends. */
@Composable
private fun oftenWords(
    repeat: EventRepeat,
    weekdays: List<StringResource>,
): String {
    val n = repeat.interval
    val (one, many) =
        when (repeat.every) {
            RepeatEvery.Day -> Res.string.tool_card_repeat_day to Res.string.tool_card_repeat_days
            RepeatEvery.Week -> Res.string.tool_card_repeat_week to Res.string.tool_card_repeat_weeks
            RepeatEvery.Month -> Res.string.tool_card_repeat_month to Res.string.tool_card_repeat_months
            RepeatEvery.Year -> Res.string.tool_card_repeat_year to Res.string.tool_card_repeat_years
        }
    val onDays = repeat.weekdays.takeIf { repeat.every == RepeatEvery.Week && it.isNotEmpty() }
    val days = onDays?.map { stringResource(weekdays[it]) }?.let { listWords(it) }
    return when {
        days != null && n == 1 -> stringResource(Res.string.tool_card_repeat_week_on, days)
        days != null -> stringResource(Res.string.tool_card_repeat_weeks_on, n, days)
        n == 1 -> stringResource(one)
        else -> stringResource(many, n)
    }
}

/** "Tue", "Tue and Thu", "Mon, Wed and Fri". */
@Composable
internal fun listWords(names: List<String>): String =
    if (names.size < 2) {
        names.joinToString()
    } else {
        stringResource(Res.string.tool_card_repeat_and, names.dropLast(1).joinToString(), names.last())
    }
