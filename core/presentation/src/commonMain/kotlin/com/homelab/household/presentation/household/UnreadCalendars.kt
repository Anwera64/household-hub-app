package com.homelab.household.presentation.household

import com.homelab.household.domain.model.HouseholdEvents
import com.homelab.household.domain.model.UnreadableCalendar

/** The calendars whose events are missing from what is shown, as the notice over it says them. */
sealed interface UnreadCalendars {
    /** Named in the notice itself: "Liam's Work calendar", or "your Home calendar" when [isYours]. */
    data class One(
        val calendar: String,
        val owner: String,
        val isYours: Boolean,
    ) : UnreadCalendars

    /** Only counted, until See which names them by whose they are ([people]). */
    data class Several(
        val count: Int,
        val people: List<UnreadPerson>,
    ) : UnreadCalendars
}

data class UnreadPerson(
    val name: String,
    val calendars: List<String>,
)

/**
 * What to say about the calendars [answers] couldn't read: each counted once however many answers it
 * is missing from, grouped in the order of [people]. Null when everything was read.
 */
fun unreadCalendars(
    answers: List<HouseholdEvents>,
    people: List<HouseholdPerson>,
): UnreadCalendars? {
    val unread = answers.flatMap { it.unreadable }.distinct().groupBy(UnreadableCalendar::memberId)
    val owners = people.filter { it.id in unread }
    val groups = owners.map { UnreadPerson(it.name, unread.getValue(it.id).map(UnreadableCalendar::calendarName)) }
    return when (val count = groups.sumOf { it.calendars.size }) {
        0 -> {
            null
        }

        1 -> {
            val owner = owners.single()
            UnreadCalendars.One(groups.single().calendars.single(), owner = owner.name, isYours = owner.isYou)
        }

        else -> {
            UnreadCalendars.Several(count, groups)
        }
    }
}

/**
 * Whether there are calendars and not one of them could be read. Nothing on is then not something the
 * hub knows, so it must never be shown as a free week.
 */
val HouseholdEvents.noneReadable: Boolean
    get() = unreadable.isNotEmpty() && unreadable.size >= members.sumOf { it.calendars }
