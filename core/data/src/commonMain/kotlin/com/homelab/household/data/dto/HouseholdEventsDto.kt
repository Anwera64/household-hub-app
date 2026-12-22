package com.homelab.household.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The household's events in a window, what each member shares, and the calendars that couldn't be read. */
@Serializable
data class HouseholdEventsDto(
    val events: List<HouseholdEventDto> = emptyList(),
    val members: List<HouseholdMemberDto> = emptyList(),
    val unreadable: List<UnreadableCalendarDto> = emptyList(),
)

@Serializable
data class HouseholdEventDto(
    val id: String,
    val title: String,
    @SerialName("start_time") val startTime: String,
    @SerialName("end_time") val endTime: String,
    val description: String? = null,
    val location: String? = null,
    @SerialName("is_all_day") val isAllDay: Boolean = false,
    val repeat: RepeatDto? = null,
    @SerialName("occurrence_start") val occurrenceStart: String? = null,
    val owners: List<EventOwnerDto> = emptyList(),
)

@Serializable
data class EventOwnerDto(
    @SerialName("member_id") val memberId: String,
    @SerialName("calendar_name") val calendarName: String,
    @SerialName("read_only") val readOnly: Boolean = false,
)

/** How many of a member's calendars this one can see. */
@Serializable
data class HouseholdMemberDto(
    @SerialName("member_id") val memberId: String,
    val calendars: Int,
)

@Serializable
data class UnreadableCalendarDto(
    @SerialName("member_id") val memberId: String,
    @SerialName("calendar_name") val calendarName: String,
)

@Serializable
data class RepeatDto(
    val frequency: String,
    val interval: Int = 1,
    val days: List<String> = emptyList(),
    val until: String? = null,
    val count: Int? = null,
)
