package com.homelab.household.data.mapper

import com.homelab.household.data.dto.EventOwnerDto
import com.homelab.household.data.dto.HouseholdEventDto
import com.homelab.household.data.dto.HouseholdEventsDto
import com.homelab.household.domain.model.EventOwner
import com.homelab.household.domain.model.HouseholdEvent
import com.homelab.household.domain.model.HouseholdEvents
import com.homelab.household.domain.model.MemberCalendars
import com.homelab.household.domain.model.UnreadableCalendar
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
object HouseholdEventsDataMapper {
    fun toDomain(dto: HouseholdEventsDto): HouseholdEvents =
        HouseholdEvents(
            events = dto.events.map(::toDomain),
            members = dto.members.map { MemberCalendars(memberId = it.memberId, calendars = it.calendars) },
            unreadable =
                dto.unreadable.map { UnreadableCalendar(memberId = it.memberId, calendarName = it.calendarName) },
        )

    private fun toDomain(dto: HouseholdEventDto): HouseholdEvent =
        HouseholdEvent(
            id = dto.id,
            title = dto.title,
            start = hubInstant(dto.startTime),
            end = hubInstant(dto.endTime),
            allDay = dto.isAllDay,
            description = dto.description?.ifBlank { null },
            location = dto.location?.trim()?.ifBlank { null },
            repeat =
                dto.repeat?.let { rule ->
                    ProposalDetailsDataMapper.repeatOf(
                        frequency = rule.frequency,
                        interval = rule.interval,
                        days = rule.days,
                        until = rule.until,
                        count = rule.count,
                    )
                },
            occurrenceStart = dto.occurrenceStart?.let(::hubInstant),
            owners = dto.owners.map(::toDomain),
        )

    private fun toDomain(dto: EventOwnerDto): EventOwner =
        EventOwner(memberId = dto.memberId, calendarName = dto.calendarName, readOnly = dto.readOnly)
}
