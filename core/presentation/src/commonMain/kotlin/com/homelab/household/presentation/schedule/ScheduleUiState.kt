package com.homelab.household.presentation.schedule

import com.homelab.household.presentation.eventdetails.EventDetails
import com.homelab.household.presentation.household.HouseholdPerson
import com.homelab.household.presentation.household.UnreadCalendars
import com.homelab.household.presentation.memories.LocalEventTime
import com.homelab.household.presentation.memories.LocalTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

data class ScheduleUiState(
    val status: ScheduleStatus = ScheduleStatus.Loading,
    /** The signed-in member, once known. */
    val you: HouseholdPerson? = null,
    /** The chips after Everyone. */
    val people: List<HouseholdPerson> = emptyList(),
    /** The member whose events show, or null for everyone's. */
    val chosen: HouseholdPerson? = null,
    /** The member has no calendar connected, so the connect card stands over the rest. */
    val offersToConnect: Boolean = false,
    /** The calendars missing from the weeks loaded so far, whichever chip is chosen. */
    val unread: UnreadCalendars? = null,
    /** See which was tapped, so the notice names them. */
    val namesUnread: Boolean = false,
    /** The chosen member shares no calendars, which is not the same as a quiet week. */
    val sharesNothing: Boolean = false,
    val weeks: List<ScheduleWeek> = emptyList(),
    val nextWeek: NextWeek = NextWeek.Waiting,
    /** The days whose cards stand empty while the first week is on its way. */
    val arriving: List<DayHeading> = emptyList(),
    /** The event that was tapped, while its details are open over the rest. */
    val openEvent: EventDetails? = null,
)

sealed interface ScheduleStatus {
    data object Loading : ScheduleStatus

    data object Ready : ScheduleStatus

    /** The hub answered, but not one of the household's calendars did. */
    data object NoneReadable : ScheduleStatus

    data object Unreachable : ScheduleStatus

    data object Failed : ScheduleStatus
}

/** The week after the last one shown. */
sealed interface NextWeek {
    /** Not asked for yet: it is when the end of the list is reached. */
    data object Waiting : NextWeek

    data class Loading(
        val firstDay: DayHeading,
    ) : NextWeek

    /** It didn't load, so nothing is known [after] this day. */
    data class Failed(
        val after: ScheduleDate,
    ) : NextWeek
}

/** Seven days, as one of two things: the days with something on, or one card saying nothing is. */
sealed interface ScheduleWeek {
    data class Days(
        val days: List<ScheduleDay>,
    ) : ScheduleWeek

    data class Quiet(
        val heading: WeekHeading,
        val first: ScheduleDate,
        val last: ScheduleDate,
        val quietFor: QuietFor,
    ) : ScheduleWeek
}

/** What a quiet week is called. [Dates] has no name, only its dates. */
enum class WeekHeading { ThisWeek, NextWeek, Dates }

/** Who a quiet week has nothing on for: the chosen chip. */
sealed interface QuietFor {
    data object Anyone : QuietFor

    data object You : QuietFor

    data class Member(
        val name: String,
    ) : QuietFor
}

data class ScheduleDay(
    val heading: DayHeading,
    val rows: List<ScheduleRow>,
)

data class DayHeading(
    val name: DayName,
    val date: ScheduleDate,
)

enum class DayName { Today, Tomorrow, Weekday }

/** A day on the member's phone. [isoDay] is 1 for Monday through 7 for Sunday, [month] 1 for January. */
data class ScheduleDate(
    val isoDay: Int,
    val day: Int,
    val month: Int,
)

/**
 * One event on one day. [time] is null when it is on all day. [id] and [occurrenceStart] say which event
 * it is, and which date of it when it repeats.
 */
@OptIn(ExperimentalTime::class)
data class ScheduleRow(
    val id: String,
    val occurrenceStart: Instant?,
    val title: String,
    val time: LocalTime?,
    val place: String?,
    val owners: List<String>,
    val colours: List<String>,
)

/** The ways out of Schedule, once each. */
sealed interface ScheduleEvent {
    data object Profile : ScheduleEvent

    data object ConnectCalendar : ScheduleEvent

    /** A new chat that asks to change the event with this [title], on the date it [start]s. */
    data class EditInChat(
        val title: String,
        val start: LocalEventTime,
    ) : ScheduleEvent
}
