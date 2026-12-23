package com.homelab.household.app.screens.schedule

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import com.homelab.household.app.testing.FakeScheduleHub
import com.homelab.household.app.testing.FakeScheduleHub.Companion.EMMA
import com.homelab.household.app.testing.FakeScheduleHub.Companion.LIAM
import com.homelab.household.app.testing.runScreenTest
import com.homelab.household.presentation.schedule.NextWeek
import com.homelab.household.presentation.schedule.ScheduleAction
import com.homelab.household.presentation.schedule.ScheduleStatus
import com.homelab.household.presentation.schedule.ScheduleUiState
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Schedule tab with the real stack under it; only the hub is faked. */
@OptIn(ExperimentalTestApi::class)
class ScheduleScreenTest {
    private val hub = FakeScheduleHub()

    /** Two things a day, so the first week is taller than the screen. */
    private fun hasAFullWeek() {
        (0..6).forEach { day ->
            hub.hasOn(EMMA, "Breakfast $day", day = day, hour = 8)
            hub.hasOn(EMMA, "Supper $day", day = day, hour = 20)
        }
        hub.hasOn(LIAM, "Swimming", day = 9)
    }

    private fun frame(matching: (ScheduleUiState) -> Boolean) = ScheduleUiStateProvider().values.first(matching)

    @Test
    fun `GIVEN the household's week WHEN Schedule opens THEN each event shows when and where it is and whose`() {
        hub.hasOn(LIAM, "Clinic run", day = 0, hour = 8, place = "Hospital Clínic")
        hub.hasOn(EMMA, "Dinner together", day = 0, hour = 19, place = "Home", alsoOf = LIAM)
        hub.hasOn(EMMA, "Marta stays over", day = 1, hour = null)

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                seesEveryoneChosen()
                seesToday()
                seesEvent("Clinic run")
                seesTime("08:00")
                seesWhereAndWhose("Hospital Clínic", "Liam")
                seesItIsBothOfTheirs("Home")
                seesEvent("Marta stays over")
                seesAllDay()
            }
        }
    }

    @Test
    fun `GIVEN a full week WHEN Schedule opens THEN the next week isn't asked for until the end is reached`() {
        hasAFullWeek()

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                seesEvent("Breakfast 0")
                hub.goesOffline()
                scrollsTo("Supper 6")
                seesTheNextWeekDidNotLoad()
                hub.comesBack()
                tapsTryAgain()
                scrollsTo("Swimming")
                seesEvent("Swimming")
            }
        }
    }

    @Test
    fun `GIVEN a full week WHEN it is scrolled THEN the events disappear behind the header`() {
        hasAFullWeek()

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                seesEvent("Breakfast 0")
                scrollsBehindTheHeaderTo("Supper 6")
            }
        }
    }

    @Test
    fun `GIVEN a full week WHEN its end is reached THEN the next week loads below it`() {
        hasAFullWeek()

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                seesEvent("Breakfast 0")
                scrollsTo("Supper 6")
                waitsForEvent("Swimming")
                scrollsTo("Swimming")
                seesEvent("Swimming")
            }
        }
    }

    @Test
    fun `GIVEN Schedule still loading WHEN it is shown THEN its days wait under their headings`() =
        runComposeUiTest {
            scheduleContent(frame { it.status == ScheduleStatus.Loading })

            onSchedule {
                seesToday()
                seesDaysArriving()
            }
        }

    @Test
    fun `GIVEN Liam's events and Emma's WHEN Liam's chip is chosen THEN only his show`() {
        hub.hasOn(LIAM, "Clinic run", day = 0)
        hub.hasOn(EMMA, "Studio jury", day = 0)

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                seesEvent("Studio jury")
                chooses("Liam")
                seesEvent("Clinic run")
                doesNotSeeEvent("Studio jury")
            }
        }
    }

    @Test
    fun `GIVEN Liam shares nothing WHEN his chip is chosen THEN it says he shares no calendars`() {
        hub.hasOn(EMMA, "Studio jury", day = 0)
        hub.shares(LIAM, calendars = 0)

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                chooses("Liam")
                seesSharesNoCalendars("Liam")
            }
        }
    }

    @Test
    fun `GIVEN nothing on this week WHEN Schedule opens THEN it says so and the next week shows below`() {
        hub.hasOn(LIAM, "Dentist", day = 7)

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                seesAQuietWeek()
                seesEvent("Dentist")
            }
        }
    }

    @Test
    fun `GIVEN the quiet week the canvas draws WHEN it is shown THEN it names the last day it is quiet until`() =
        runComposeUiTest {
            scheduleContent(ScheduleUiStateProvider().values.elementAt(QUIET))

            onSchedule { seesNothingOnUntilWednesday13January() }
        }

    @Test
    fun `GIVEN no calendar connected WHEN Schedule opens THEN it offers to connect one over what the household shares`() {
        hub.hasNoCalendarOfEmmas()
        hub.hasOn(LIAM, "Clinic run", day = 0)
        val outside = ScheduleSurroundings()

        runScreenTest {
            scheduleScreen(hub, outside)

            onSchedule {
                isOfferedToConnect()
                seesEvent("Clinic run")
                tapsConnect()
            }
        }

        assertEquals(1, outside.connectsOpened)
    }

    @Test
    fun `GIVEN no calendar connected WHEN the member comes back with one THEN the offer is gone and its events show`() {
        hub.hasNoCalendarOfEmmas()
        val outside = ScheduleSurroundings()

        runScreenTest {
            scheduleScreen(hub, outside)

            onSchedule(outside) {
                isOfferedToConnect()
                hub.connectsEmmas()
                hub.hasOn(EMMA, "Studio jury", day = 0)
                comesBackWithACalendarConnected()
                seesEvent("Studio jury")
                isNoLongerOfferedToConnect()
            }
        }
    }

    @Test
    fun `GIVEN one of Liam's calendars couldn't be read WHEN Schedule opens THEN it is named over the rest`() {
        hub.hasOn(EMMA, "Studio jury", day = 0)
        hub.cannotRead(LIAM to "Work")

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                seesOneUnread("Liam", "Work")
                seesEvent("Studio jury")
            }
        }
    }

    @Test
    fun `GIVEN one of your calendars couldn't be read WHEN Schedule opens THEN it says it is yours`() {
        hub.cannotRead(EMMA to "Home")

        runScreenTest {
            scheduleScreen(hub)

            onSchedule { seesYoursUnread("Home") }
        }
    }

    @Test
    fun `GIVEN several calendars couldn't be read WHEN See which and then Hide are tapped THEN they are named and then only counted`() {
        hub.hasOn(EMMA, "Studio jury", day = 0)
        hub.cannotRead(LIAM to "Work", LIAM to "Gym", EMMA to "Home")

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                seesHowManyUnread(3)
                doesNotSeeUnreadOf("Liam", "Work, Gym")
                tapsSeeWhich()
                seesUnreadOf("Emma", "Home")
                seesUnreadOf("Liam", "Work, Gym")
                tapsHide()
                doesNotSeeUnreadOf("Liam", "Work, Gym")
                seesHowManyUnread(3)
            }
        }
    }

    @Test
    fun `GIVEN no calendar could be read WHEN Try again is tapped once they answer THEN the week shows`() {
        hub.hasOn(EMMA, "Studio jury", day = 0)
        hub.shares(EMMA, calendars = 1)
        hub.shares(LIAM, calendars = 1)
        hub.cannotRead(EMMA to "Home", LIAM to "Work")

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                seesNoCalendarCouldBeRead()
                hub.cannotRead()
                tapsTryAgain()
                seesEvent("Studio jury")
            }
        }
    }

    @Test
    fun `GIVEN an unreachable hub WHEN Try again is tapped once it is back THEN the week shows`() {
        hub.hasOn(EMMA, "Studio jury", day = 0)
        hub.goesOffline()

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                seesTheHubIsUnreachable()
                hub.comesBack()
                tapsTryAgain()
                seesEvent("Studio jury")
            }
        }
    }

    @Test
    fun `GIVEN a next week that didn't load WHEN Try again is tapped THEN it is asked for again`() {
        val actions = mutableListOf<ScheduleAction>()

        runComposeUiTest {
            scheduleContent(frame { it.nextWeek is NextWeek.Failed }, onAction = { actions += it })

            onSchedule {
                scrollsToTheEnd()
                seesNothingLoadedAfterWednesday13January()
                tapsTryAgain()
            }
        }

        assertEquals(listOf<ScheduleAction>(ScheduleAction.LoadNextWeek), actions)
    }

    @Test
    fun `GIVEN Schedule WHEN your avatar is tapped THEN your profile opens`() {
        val outside = ScheduleSurroundings()

        runScreenTest {
            scheduleScreen(hub, outside)

            onSchedule {
                seesEveryoneChosen()
                opensTheirProfile()
            }
        }

        assertEquals(1, outside.profilesOpened)
    }

    @Test
    fun `GIVEN Schedule WHEN an event is tapped THEN its details show with its notes`() {
        hub.hasOn(
            EMMA,
            "Dinner together",
            day = 1,
            hour = 19,
            place = "Can Pere",
            alsoOf = LIAM,
            notes = "Liam brings the bread.",
            weekly = true,
        )

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                opensEvent("Dinner together")
                seesWhen(hub.dateOf(day = 1), from = "19:00", to = "20:00")
                seesItRepeatsWeekly(hub.dateOf(day = 1))
                seesWhere("Can Pere")
                seesWhose("Emma and Liam")
                seesCalendar("Home")
                seesNotes("Liam brings the bread.")
                canEdit()
            }
        }
    }

    @Test
    fun `GIVEN an event without notes WHEN it is tapped THEN no notes show`() {
        hub.hasOn(EMMA, "Studio jury", day = 0, hour = null)

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                opensEvent("Studio jury")
                seesItIsAllDay(hub.dateOf(day = 0))
                doesNotSeeItRepeats()
                doesNotSeeNotes()
            }
        }
    }

    @Test
    fun `GIVEN a long note WHEN the event is tapped THEN the sheet fits the screen and the note can be scrolled`() {
        hub.hasOn(EMMA, "Studio jury", day = 0, notes = (1..80).joinToString("\n") { "Board $it" })

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                opensEvent("Studio jury")
                seesTheDetailsFitTheScreen()
                seesTheNoteGoesOn()
                scrollsTheNoteToItsEnd()
                canEdit()
            }
        }
    }

    @Test
    fun `GIVEN an event's details open WHEN they are closed THEN Schedule shows without them`() {
        hub.hasOn(EMMA, "Studio jury", day = 0)

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                opensEvent("Studio jury")
                closesDetails()
                seesEvent("Studio jury")
            }
        }
    }

    @Test
    fun `GIVEN an event you can change WHEN Edit is tapped THEN a chat opens with a message naming the event and its date`() {
        hub.hasOn(EMMA, "Dinner together", day = 1, hour = 19)
        val outside = ScheduleSurroundings()

        runScreenTest {
            scheduleScreen(hub, outside)

            onSchedule {
                opensEvent("Dinner together")
                editsEvent()
                seesDetailsClosed()
            }

            assertEquals(
                listOf(askedToChange("Dinner together", hub.dateOf(day = 1), at = "19:00")),
                outside.editsAsked,
            )
        }
    }

    @Test
    fun `GIVEN an all-day event WHEN Edit is tapped THEN the message names the date without a time`() {
        hub.hasOn(EMMA, "Marta stays over", day = 1, hour = null)
        val outside = ScheduleSurroundings()

        runScreenTest {
            scheduleScreen(hub, outside)

            onSchedule {
                opensEvent("Marta stays over")
                editsEvent()
                seesDetailsClosed()
            }

            assertEquals(listOf(askedToChange("Marta stays over", hub.dateOf(day = 1), at = null)), outside.editsAsked)
        }
    }

    @Test
    fun `GIVEN an event only on Liam's calendar WHEN it is tapped THEN there is no Edit and it says why`() {
        hub.hasOn(LIAM, "Clinic run", day = 0)

        runScreenTest {
            scheduleScreen(hub)

            onSchedule {
                opensEvent("Clinic run")
                cannotEditSinceOnly("Liam")
            }
        }
    }

    private companion object {
        /** Where the quiet week is among the canvas's frames. */
        const val QUIET = 3
    }
}
