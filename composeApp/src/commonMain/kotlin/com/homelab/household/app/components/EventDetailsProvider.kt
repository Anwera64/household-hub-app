package com.homelab.household.app.components

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.homelab.household.domain.model.EventRepeat
import com.homelab.household.domain.model.RepeatEvery
import com.homelab.household.presentation.eventdetails.EventChange
import com.homelab.household.presentation.eventdetails.EventDetails
import com.homelab.household.presentation.household.HouseholdPerson
import com.homelab.household.presentation.memories.LocalEventTime
import com.homelab.household.presentation.memories.LocalTime

/** An event's details in each state the canvas draws, one per frame. */
class EventDetailsProvider : PreviewParameterProvider<EventDetails> {
    private val emma = HouseholdPerson(id = "emma", name = "Emma", avatarColor = "#3C6E4E", isYou = true)
    private val liam = HouseholdPerson(id = "liam", name = "Liam", avatarColor = "#C05638")

    private fun thursday(
        hour: Int,
        minute: Int,
    ) = LocalEventTime(isoDay = 4, day = 7, month = 1, time = LocalTime(hour, minute))

    private fun monday(hour: Int) = LocalEventTime(isoDay = 1, day = 11, month = 1, time = LocalTime(hour, minute = 0))

    private val dinner =
        EventDetails(
            title = "Dinner together",
            start = thursday(19, 30),
            end = thursday(21, 0),
            repeat = EventRepeat(RepeatEvery.Week, weekdays = listOf(3)),
            place = "Home",
            owners = listOf(emma, liam),
            calendars = listOf("Family"),
            notes = "Liam brings the bread. Table for four if Marta comes.",
            change = EventChange.Allowed,
        )

    private val named =
        listOf(
            "An event with everything" to dinner,
            "All day, no repeat or notes" to
                dinner.copy(
                    title = "Marta stays over",
                    start = LocalEventTime(isoDay = 5, day = 8, month = 1, time = null),
                    end = null,
                    repeat = null,
                    notes = null,
                ),
            "A long note" to
                dinner.copy(
                    title = "Studio jury",
                    start = monday(9),
                    end = monday(13),
                    repeat = null,
                    place = "UPC Barcelona, ETSAB · Room 2.3",
                    owners = listOf(emma),
                    calendars = listOf("Work"),
                    notes = LONG_NOTE,
                ),
            "Only on someone else's calendar" to
                dinner.copy(
                    title = "Clinic run",
                    start = thursday(8, 0),
                    end = thursday(9, 30),
                    repeat = null,
                    place = "Hospital Clínic",
                    owners = listOf(liam),
                    calendars = listOf("Work"),
                    notes = null,
                    change = EventChange.OnlyOwners(listOf("Liam")),
                ),
            "On a read-only calendar" to
                dinner.copy(
                    title = "Jury prep · panel review",
                    start = thursday(14, 30),
                    end = thursday(16, 0),
                    repeat = null,
                    place = "UPC Barcelona",
                    owners = listOf(emma),
                    calendars = listOf("UPC timetable"),
                    notes = null,
                    change = EventChange.ReadOnlyCalendar,
                ),
        )

    override val values: Sequence<EventDetails> = named.map { it.second }.asSequence()

    override fun getDisplayName(index: Int): String = named[index].first

    private companion object {
        val LONG_NOTE =
            """
            Panel: Prof. Ferrer, Prof. Vidal and an outside critic from the city planning office.

            Bring the printed boards (A1, four of them), the model in its box, and the USB stick with the presentation as a backup.

            Ten minutes to present, then twenty for questions. Open with the site analysis, then the section through the courtyard, then the material samples.

            Arrive by 08:30 to pin up. The room is locked until 08:15, so ask at the porter's desk for the key.

            Questions they asked last time: why the courtyard faces north, how the roof drains, and what the ground floor does on a Sunday. Have the sun study and the drainage sketch ready.

            After the jury: lunch with the studio group at the bar across the street, then hand the model back to the workshop before 17:00.
            """.trimIndent()
    }
}
