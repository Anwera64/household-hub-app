package com.homelab.household.app.screens.calendarchoose

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.homelab.household.app.testing.FakeMembersHub
import com.homelab.household.app.testing.FakeMembersHub.FakeCalendarSource
import com.homelab.household.app.testing.StillTheme
import com.homelab.household.app.testing.runScreenTest
import com.homelab.household.domain.model.CalendarSource
import com.homelab.household.presentation.calendarchoose.CalendarChooseAction
import com.homelab.household.presentation.calendarchoose.CalendarChooseStatus
import com.homelab.household.presentation.calendarchoose.CalendarChooseUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Canvas: CalPickA, CalPickFailed. Which of the account's calendars agents read (#252). */
@OptIn(ExperimentalTestApi::class)
class CalendarChooseScreenTest {
    private fun emmasAccount() =
        FakeMembersHub().apply {
            hasACalendar()
            hasCalendars(
                FakeCalendarSource("c1", "Home"),
                FakeCalendarSource("c2", "Work"),
                FakeCalendarSource("c3", "Holidays in Spain", writable = false, picked = false),
            )
        }

    @Test
    fun `GIVEN an account with calendars WHEN the list opens THEN the ones she can edit are on and the read only one is off`() =
        runScreenTest {
            calendarChooseScreen(emmasAccount())

            onCalendarChoose {
                seesTheCalendarsTheyCanEdit()
                seesItIsRead("Home")
                seesItIsRead("Work")
                seesTheReadOnlyCalendars()
                seesItIsNotRead("Holidays in Spain")
                seesHowManyAreOn(on = 2, of = 3)
            }
        }

    @Test
    fun `GIVEN work is read WHEN Emma turns it off and is done THEN the hub reads home only and the list closes`() =
        runScreenTest {
            val hub = emmasAccount()
            var done = false
            calendarChooseScreen(hub, onDone = { done = true })

            onCalendarChoose {
                turnsOver("Work")
                seesHowManyAreOn(on = 1, of = 3)
                isDone()
            }

            waitUntil(timeoutMillis = WAIT) { done }
            assertEquals(listOf(true, false, false), hub.calendars.map { it.picked })
        }

    @Test
    fun `GIVEN the account doesn't answer WHEN the list opens THEN it says so and trying again shows the calendars`() =
        runScreenTest {
            val hub = emmasAccount().apply { cannotListCalendars() }
            calendarChooseScreen(hub)

            onCalendarChoose { seesTheAccountDidNotAnswer() }
            hub.canListCalendarsAgain()
            onCalendarChoose {
                triesAgain()
                seesItIsRead("Home")
            }
        }

    @Test
    fun `GIVEN the hub can't save WHEN Emma is done THEN it says so and her switches stay`() =
        runScreenTest {
            val hub = emmasAccount().apply { cannotSaveCalendars() }
            var done = false
            calendarChooseScreen(hub, onDone = { done = true })

            onCalendarChoose {
                turnsOver("Holidays in Spain")
                isDone()
                seesItCouldNotSave()
                seesItIsRead("Holidays in Spain")
            }
            assertTrue(!done)
        }

    @Test
    fun `GIVEN a calendar that is on WHEN the member picks Shared THEN it shows as shared`() =
        runScreenTest {
            calendarChooseScreen(emmasAccount())

            onCalendarChoose {
                seesPrivate("Home")
                shares("Home")
                seesShared("Home")
            }
        }

    @Test
    fun `GIVEN Home shared WHEN Emma is done THEN the hub keeps Home shared and the list closes`() =
        runScreenTest {
            val hub = emmasAccount()
            var done = false
            calendarChooseScreen(hub, onDone = { done = true })

            onCalendarChoose {
                shares("Home")
                isDone()
            }

            waitUntil(timeoutMillis = WAIT) { done }
            assertEquals(listOf(true, false, false), hub.calendars.map { it.shared })
        }

    @Test
    fun `GIVEN a calendar that is off WHEN the list is shown THEN it offers no Private or Shared choice`() =
        runScreenTest {
            calendarChooseScreen(
                FakeMembersHub().apply {
                    hasACalendar()
                    hasCalendars(FakeCalendarSource("c1", "Home"), FakeCalendarSource("c2", "Work", picked = false))
                },
            )

            onCalendarChoose {
                seesTheSharingChoiceNamedAfter("Home")
                isOfferedNoSharingFor("Work")
            }
        }

    @Test
    fun `GIVEN a read only calendar that is on WHEN the list is shown THEN it offers no Private or Shared choice`() =
        runScreenTest {
            calendarChooseContent(
                ready().let { it.copy(calendars = it.calendars.map { c -> c.copy(picked = true) }) },
                onAction = {},
            )

            onCalendarChoose { isOfferedNoSharingFor("Holidays in Spain") }
        }

    @Test
    fun `GIVEN a calendar that is on WHEN the list is shown THEN its Private or Shared choice is named after it`() =
        runScreenTest {
            calendarChooseScreen(emmasAccount())

            onCalendarChoose { seesTheSharingChoiceNamedAfter("Work") }
        }

    @Test
    fun `GIVEN Work is shared WHEN Emma keeps it private THEN the list is asked to make Work private`() =
        runScreenTest {
            val actions = mutableListOf<CalendarChooseAction>()
            calendarChooseContent(
                ready().let {
                    it.copy(
                        calendars = it.calendars.map { c ->
                            if (c.key ==
                                "c2"
                            ) {
                                c.copy(shared = true)
                            } else {
                                c
                            }
                        },
                    )
                },
                onAction = { actions += it },
            )

            onCalendarChoose { keepsPrivate("Work") }

            assertEquals(listOf<CalendarChooseAction>(CalendarChooseAction.SetShared("c2", shared = false)), actions)
        }

    @Test
    fun `GIVEN work is read WHEN Emma turns it over THEN the list is asked to turn work over`() =
        runScreenTest {
            val actions = mutableListOf<CalendarChooseAction>()
            calendarChooseContent(ready(), onAction = { actions += it })

            onCalendarChoose { turnsOver("Work") }

            assertEquals(listOf<CalendarChooseAction>(CalendarChooseAction.Toggle("c2")), actions)
        }

    @Test
    fun `GIVEN the calendars are shown WHEN Emma is done THEN the list is asked to finish`() =
        runScreenTest {
            val actions = mutableListOf<CalendarChooseAction>()
            calendarChooseContent(ready(), onAction = { actions += it })

            onCalendarChoose { isDone() }

            assertEquals(listOf<CalendarChooseAction>(CalendarChooseAction.Done), actions)
        }

    @Test
    fun `GIVEN the account didn't answer WHEN Emma tries again THEN the list is asked to load again`() =
        runScreenTest {
            val actions = mutableListOf<CalendarChooseAction>()
            calendarChooseContent(CalendarChooseUiState(status = CalendarChooseStatus.LoadFailed), onAction = {
                actions +=
                    it
            })

            onCalendarChoose {
                seesTheAccountDidNotAnswer()
                triesAgain()
            }

            assertEquals(listOf<CalendarChooseAction>(CalendarChooseAction.Retry), actions)
        }

    private fun ready() =
        CalendarChooseUiState(
            status = CalendarChooseStatus.Ready,
            calendars =
                listOf(
                    CalendarSource(key = "c1", name = "Home", writable = true, picked = true),
                    CalendarSource(key = "c2", name = "Work", writable = true, picked = true),
                    CalendarSource(key = "c3", name = "Holidays in Spain", writable = false, picked = false),
                ),
        )

    /** The list drawn from [state] alone, with each action handed to [onAction]. */
    private fun ComposeUiTest.calendarChooseContent(
        state: CalendarChooseUiState,
        onAction: (CalendarChooseAction) -> Unit,
    ) {
        setContent {
            StillTheme { CalendarChooseContent(state = state, onAction = onAction) }
        }
    }

    private companion object {
        const val WAIT = 5_000L
    }
}
