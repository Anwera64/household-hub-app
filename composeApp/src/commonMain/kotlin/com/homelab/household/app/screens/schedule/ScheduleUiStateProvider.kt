package com.homelab.household.app.screens.schedule

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.homelab.household.app.components.EventDetailsProvider
import com.homelab.household.presentation.household.HouseholdPerson
import com.homelab.household.presentation.household.UnreadCalendars
import com.homelab.household.presentation.household.UnreadPerson
import com.homelab.household.presentation.memories.LocalTime
import com.homelab.household.presentation.schedule.DayHeading
import com.homelab.household.presentation.schedule.DayName
import com.homelab.household.presentation.schedule.NextWeek
import com.homelab.household.presentation.schedule.QuietFor
import com.homelab.household.presentation.schedule.ScheduleDate
import com.homelab.household.presentation.schedule.ScheduleDay
import com.homelab.household.presentation.schedule.ScheduleRow
import com.homelab.household.presentation.schedule.ScheduleStatus
import com.homelab.household.presentation.schedule.ScheduleUiState
import com.homelab.household.presentation.schedule.ScheduleWeek
import com.homelab.household.presentation.schedule.WeekHeading

/** Schedule in each state the canvas draws, one per frame. `ScheduleScreenTest` renders them all. */
class ScheduleUiStateProvider : PreviewParameterProvider<ScheduleUiState> {
    private val emma = HouseholdPerson(id = "emma", name = "Emma", avatarColor = "#3C6E4E", isYou = true)
    private val liam = HouseholdPerson(id = "liam", name = "Liam", avatarColor = "#C05638")

    private val thursday = DayHeading(DayName.Today, ScheduleDate(isoDay = 4, day = 7, month = 1))
    private val friday = DayHeading(DayName.Tomorrow, ScheduleDate(isoDay = 5, day = 8, month = 1))
    private val monday = DayHeading(DayName.Weekday, ScheduleDate(isoDay = 1, day = 11, month = 1))
    private val wednesday = ScheduleDate(isoDay = 3, day = 13, month = 1)
    private val nextThursday = DayHeading(DayName.Weekday, ScheduleDate(isoDay = 4, day = 14, month = 1))

    private fun row(
        title: String,
        time: LocalTime?,
        place: String,
        vararg owners: HouseholdPerson,
    ) = ScheduleRow(
        id = title,
        occurrenceStart = null,
        title = title,
        time = time,
        place = place,
        owners = owners.map { it.name },
        colours = owners.map { it.avatarColor },
    )

    private val week =
        ScheduleWeek.Days(
            listOf(
                ScheduleDay(
                    thursday,
                    listOf(
                        row("Clinic run", LocalTime(8, 0), "Hospital Clínic", liam),
                        row("Jury prep · panel review", LocalTime(14, 30), "UPC Barcelona", emma),
                        row("Dinner together", LocalTime(19, 30), "Home", emma, liam),
                    ),
                ),
                ScheduleDay(
                    friday,
                    listOf(
                        row("Marta stays over", null, "Home", emma, liam),
                        row("Print shop cutoff", LocalTime(18, 0), "Carrer de Balmes", emma),
                    ),
                ),
                ScheduleDay(monday, listOf(row("Studio jury", LocalTime(9, 0), "UPC Barcelona", emma))),
            ),
        )
    private val quietWeek =
        ScheduleWeek.Quiet(
            heading = WeekHeading.ThisWeek,
            first = thursday.date,
            last = wednesday,
            quietFor = QuietFor.Anyone,
        )
    private val laterWeek =
        ScheduleWeek.Days(
            listOf(ScheduleDay(nextThursday, listOf(row("Dentist", LocalTime(10, 0), "Clínica Sants", liam)))),
        )

    private val ready =
        ScheduleUiState(
            status = ScheduleStatus.Ready,
            you = emma,
            people = listOf(emma, liam),
            weeks = listOf(week),
        )
    private val several =
        ready.copy(
            unread =
                UnreadCalendars.Several(
                    count = 3,
                    people = listOf(UnreadPerson("Emma", listOf("Home")), UnreadPerson("Liam", listOf("Work", "Gym"))),
                ),
        )

    private val named =
        listOf(
            "Everyone, with the next week loading" to ready.copy(nextWeek = NextWeek.Loading(nextThursday)),
            "First load" to
                ready.copy(status = ScheduleStatus.Loading, weeks = emptyList(), arriving = listOf(thursday, friday)),
            "A member who shares nothing" to ready.copy(chosen = liam, sharesNothing = true),
            "A quiet week" to ready.copy(weeks = listOf(quietWeek, laterWeek)),
            "No calendar yet" to ready.copy(offersToConnect = true),
            "A calendar couldn't be read" to
                ready.copy(unread = UnreadCalendars.One("Work", owner = "Liam", isYours = false)),
            "Several calendars couldn't be read" to several,
            "Several calendars, named" to several.copy(namesUnread = true),
            "No calendar could be read" to ready.copy(status = ScheduleStatus.NoneReadable, weeks = emptyList()),
            "Hub unreachable" to ready.copy(status = ScheduleStatus.Unreachable, weeks = emptyList()),
            "The next week didn't load" to ready.copy(nextWeek = NextWeek.Failed(wednesday)),
            "An event's details" to ready.copy(openEvent = EventDetailsProvider().values.first()),
        )

    override val values: Sequence<ScheduleUiState> = named.map { it.second }.asSequence()

    override fun getDisplayName(index: Int): String = named[index].first
}
