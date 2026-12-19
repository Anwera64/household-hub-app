package com.homelab.household.data.dto

import kotlinx.serialization.Serializable

/**
 * The keys of the calendars agents may read, and of those shared with the household. Every other
 * calendar of the account is turned off and private.
 */
@Serializable
data class CalendarSourcesPickDto(
    val picked: List<String>,
    val shared: List<String>,
)
