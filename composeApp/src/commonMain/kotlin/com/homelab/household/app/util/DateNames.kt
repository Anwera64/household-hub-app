package com.homelab.household.app.util

import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.memories_month_apr
import com.homelab.household.app.resources.memories_month_aug
import com.homelab.household.app.resources.memories_month_dec
import com.homelab.household.app.resources.memories_month_feb
import com.homelab.household.app.resources.memories_month_jan
import com.homelab.household.app.resources.memories_month_jul
import com.homelab.household.app.resources.memories_month_jun
import com.homelab.household.app.resources.memories_month_mar
import com.homelab.household.app.resources.memories_month_may
import com.homelab.household.app.resources.memories_month_nov
import com.homelab.household.app.resources.memories_month_oct
import com.homelab.household.app.resources.memories_month_sep
import com.homelab.household.app.resources.tool_card_day_fri
import com.homelab.household.app.resources.tool_card_day_mon
import com.homelab.household.app.resources.tool_card_day_sat
import com.homelab.household.app.resources.tool_card_day_sun
import com.homelab.household.app.resources.tool_card_day_thu
import com.homelab.household.app.resources.tool_card_day_tue
import com.homelab.household.app.resources.tool_card_day_wed
import com.homelab.household.app.resources.tool_card_month_apr
import com.homelab.household.app.resources.tool_card_month_aug
import com.homelab.household.app.resources.tool_card_month_dec
import com.homelab.household.app.resources.tool_card_month_feb
import com.homelab.household.app.resources.tool_card_month_jan
import com.homelab.household.app.resources.tool_card_month_jul
import com.homelab.household.app.resources.tool_card_month_jun
import com.homelab.household.app.resources.tool_card_month_mar
import com.homelab.household.app.resources.tool_card_month_may
import com.homelab.household.app.resources.tool_card_month_nov
import com.homelab.household.app.resources.tool_card_month_oct
import com.homelab.household.app.resources.tool_card_month_sep
import com.homelab.household.app.resources.tool_card_weekday_fri
import com.homelab.household.app.resources.tool_card_weekday_mon
import com.homelab.household.app.resources.tool_card_weekday_sat
import com.homelab.household.app.resources.tool_card_weekday_sun
import com.homelab.household.app.resources.tool_card_weekday_thu
import com.homelab.household.app.resources.tool_card_weekday_tue
import com.homelab.household.app.resources.tool_card_weekday_wed
import com.homelab.household.presentation.memories.LocalTime

/** Monday first, as a date's `isoDay` counts from 1. */
internal val WEEKDAYS =
    listOf(
        Res.string.tool_card_weekday_mon,
        Res.string.tool_card_weekday_tue,
        Res.string.tool_card_weekday_wed,
        Res.string.tool_card_weekday_thu,
        Res.string.tool_card_weekday_fri,
        Res.string.tool_card_weekday_sat,
        Res.string.tool_card_weekday_sun,
    )

/** January first. */
internal val MONTHS =
    listOf(
        Res.string.memories_month_jan,
        Res.string.memories_month_feb,
        Res.string.memories_month_mar,
        Res.string.memories_month_apr,
        Res.string.memories_month_may,
        Res.string.memories_month_jun,
        Res.string.memories_month_jul,
        Res.string.memories_month_aug,
        Res.string.memories_month_sep,
        Res.string.memories_month_oct,
        Res.string.memories_month_nov,
        Res.string.memories_month_dec,
    )

/** "Oct" in "17 Oct". */
internal val SHORT_MONTHS =
    listOf(
        Res.string.tool_card_month_jan,
        Res.string.tool_card_month_feb,
        Res.string.tool_card_month_mar,
        Res.string.tool_card_month_apr,
        Res.string.tool_card_month_may,
        Res.string.tool_card_month_jun,
        Res.string.tool_card_month_jul,
        Res.string.tool_card_month_aug,
        Res.string.tool_card_month_sep,
        Res.string.tool_card_month_oct,
        Res.string.tool_card_month_nov,
        Res.string.tool_card_month_dec,
    )

/** "Sat" in "Sat 17 Oct". */
internal val SHORT_WEEKDAYS =
    listOf(
        Res.string.tool_card_day_mon,
        Res.string.tool_card_day_tue,
        Res.string.tool_card_day_wed,
        Res.string.tool_card_day_thu,
        Res.string.tool_card_day_fri,
        Res.string.tool_card_day_sat,
        Res.string.tool_card_day_sun,
    )

/** "09:05" */
internal fun clockWords(time: LocalTime): String =
    "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
