package com.homelab.household.presentation.schedule

import app.cash.turbine.test
import com.homelab.household.domain.exception.ServerOfflineException
import com.homelab.household.domain.exception.UpstreamGatewayException
import com.homelab.household.domain.model.CalendarConnection
import com.homelab.household.domain.model.CalendarProvider
import com.homelab.household.domain.model.EventDate
import com.homelab.household.domain.model.EventOwner
import com.homelab.household.domain.model.HouseholdEvent
import com.homelab.household.domain.model.HouseholdEvents
import com.homelab.household.domain.model.MemberCalendars
import com.homelab.household.domain.model.UnreadableCalendar
import com.homelab.household.domain.model.User
import com.homelab.household.domain.usecase.GetCalendarUseCase
import com.homelab.household.domain.usecase.GetCurrentUserUseCase
import com.homelab.household.domain.usecase.GetHouseholdWeekUseCase
import com.homelab.household.domain.usecase.ListHouseholdMembersUseCase
import com.homelab.household.presentation.household.UnreadCalendars
import com.homelab.household.presentation.household.UnreadPerson
import com.homelab.household.presentation.memories.LocalEventTime
import com.homelab.household.presentation.memories.LocalTime
import dev.mokkery.answering.calls
import dev.mokkery.answering.returns
import dev.mokkery.answering.throws
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Schedule on Thursday 7 January 2027, in a zone an hour ahead of UTC. Emma is signed in. */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTime::class)
class ScheduleViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val getHouseholdWeek = mock<GetHouseholdWeekUseCase>()
    private val listHouseholdMembers = mock<ListHouseholdMembersUseCase>()
    private val getCurrentUser = mock<GetCurrentUserUseCase>()
    private val getCalendar = mock<GetCalendarUseCase>()

    private val emma = User(id = "emma", fullName = "Emma", isAdmin = true, isActive = true, avatarColor = "#3C6E4E")
    private val liam = User(id = "liam", fullName = "Liam", isAdmin = false, isActive = true, avatarColor = "#C05638")

    /** What the phone's clock says. */
    private var now = Instant.parse("2027-01-07T09:00:00Z")

    private val dinner = event("Dinner together", "2027-01-07T18:30:00Z", "emma", "liam", place = "Home")
    private val clinic = event("Clinic run", "2027-01-08T07:00:00Z", "liam", place = "Hospital")
    private val jury = event("Studio jury", "2027-01-11T08:00:00Z", "emma")
    private val swimming = event("Swimming", "2027-01-16T10:00:00Z", "liam")

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        everySuspend { getCurrentUser() } returns emma
        everySuspend { listHouseholdMembers() } returns listOf(emma, liam)
        everySuspend { getCalendar() } returns
            CalendarConnection(
                provider = CalendarProvider.APPLE,
                account = "emma@icloud.com",
                server = "https://caldav.icloud.com",
                calendarName = "Default",
            )
        everySuspend { getHouseholdWeek(any()) } returns week()
        everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(dinner, clinic, jury)
        everySuspend { getHouseholdWeek(SECOND_WEEK) } returns week(swimming)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun event(
        title: String,
        start: String,
        vararg owners: String,
        place: String? = null,
        end: String? = null,
        allDay: Boolean = false,
    ) = HouseholdEvent(
        id = title,
        title = title,
        start = Instant.parse(start),
        end = Instant.parse(end ?: start),
        allDay = allDay,
        location = place,
        owners = owners.map { EventOwner(memberId = it, calendarName = "Home", readOnly = false) },
    )

    private fun week(
        vararg events: HouseholdEvent,
        emmaHas: Int = 2,
        liamHas: Int = 2,
        unreadable: List<UnreadableCalendar> = emptyList(),
    ) = HouseholdEvents(
        events = events.toList(),
        members = listOf(MemberCalendars("emma", emmaHas), MemberCalendars("liam", liamHas)),
        unreadable = unreadable,
    )

    private fun TestScope.opened(
        now: String = "2027-01-07T09:00:00Z",
        then: ScheduleViewModel.() -> Unit = {},
    ): ScheduleViewModel {
        this@ScheduleViewModelTest.now = Instant.parse(now)
        val viewModel =
            ScheduleViewModel(
                getHouseholdWeek = getHouseholdWeek,
                listHouseholdMembers = listHouseholdMembers,
                getCurrentUser = getCurrentUser,
                getCalendar = getCalendar,
                deviceTimeZone = { 3_600 },
                clock =
                    object : Clock {
                        override fun now() = this@ScheduleViewModelTest.now
                    },
            )
        advanceUntilIdle()
        viewModel.then()
        advanceUntilIdle()
        return viewModel
    }

    private val ScheduleViewModel.state get() = uiState.value

    private fun ScheduleViewModel.titles(week: Int = 0) =
        assertIs<ScheduleWeek.Days>(state.weeks[week]).days.flatMap { it.rows }.map { it.title }

    private fun ScheduleViewModel.quiet(week: Int = 0) = assertIs<ScheduleWeek.Quiet>(state.weeks[week])

    @Test
    fun `GIVEN today is Thursday WHEN Schedule opens THEN the week shown runs from Thursday to Wednesday`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week()

            val quiet = opened().quiet()

            assertEquals(ScheduleDate(isoDay = 4, day = 7, month = 1), quiet.first)
            assertEquals(ScheduleDate(isoDay = 3, day = 13, month = 1), quiet.last)
            assertEquals(WeekHeading.ThisWeek, quiet.heading)
            assertEquals(QuietFor.Anyone, quiet.quietFor)
        }

    @Test
    fun `GIVEN just after midnight on this phone WHEN Schedule opens THEN the week starts on the phone's own day`() =
        runTest(testDispatcher) {
            opened(now = "2027-01-06T23:10:00Z")

            verifySuspend(VerifyMode.exactly(1)) { getHouseholdWeek(FIRST_WEEK) }
        }

    @Test
    fun `GIVEN the household's week WHEN Schedule opens THEN each day shows its events with whose they are`() =
        runTest(testDispatcher) {
            val days = assertIs<ScheduleWeek.Days>(opened().state.weeks.single()).days

            assertEquals(
                listOf(
                    DayHeading(DayName.Today, ScheduleDate(isoDay = 4, day = 7, month = 1)),
                    DayHeading(DayName.Tomorrow, ScheduleDate(isoDay = 5, day = 8, month = 1)),
                    DayHeading(DayName.Weekday, ScheduleDate(isoDay = 1, day = 11, month = 1)),
                ),
                days.map { it.heading },
            )
            assertEquals(
                ScheduleRow(
                    id = "Dinner together",
                    occurrenceStart = null,
                    title = "Dinner together",
                    time = LocalTime(19, 30),
                    place = "Home",
                    owners = listOf("Emma", "Liam"),
                    colours = listOf("#3C6E4E", "#C05638"),
                ),
                days.first().rows.single(),
            )
            assertEquals(listOf("Liam"), days[1].rows.single().owners)
        }

    @Test
    fun `GIVEN a shared event the hub lists Liam first on WHEN Schedule opens THEN its colours follow the chips`() =
        runTest(testDispatcher) {
            val lunch = event("Lunch", "2027-01-07T12:00:00Z", "liam", "emma")
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(lunch)

            val row =
                assertIs<ScheduleWeek.Days>(opened().state.weeks.single())
                    .days
                    .single()
                    .rows
                    .single()

            assertEquals(listOf("Emma", "Liam"), row.owners)
            assertEquals(listOf("#3C6E4E", "#C05638"), row.colours)
        }

    @Test
    fun `GIVEN an all-day event over three days WHEN Schedule opens THEN it is first on each of them with no time`() =
        runTest(testDispatcher) {
            val stay =
                event("Marta stays over", "2027-01-07T00:00:00Z", "emma", end = "2027-01-10T00:00:00Z", allDay = true)
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(dinner, stay)

            val days = assertIs<ScheduleWeek.Days>(opened().state.weeks.single()).days

            assertEquals(listOf(7, 8, 9), days.map { it.heading.date.day })
            assertEquals(listOf("Marta stays over", "Dinner together"), days.first().rows.map { it.title })
            assertNull(days.first().rows.first().time)
        }

    @Test
    fun `GIVEN an event still on since last night WHEN Schedule opens THEN today shows it from midnight`() =
        runTest(testDispatcher) {
            val shift = event("Night shift", "2027-01-06T21:00:00Z", "liam", end = "2027-01-07T05:00:00Z")
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(shift)

            val today = assertIs<ScheduleWeek.Days>(opened().state.weeks.single()).days.single()

            assertEquals(DayName.Today, today.heading.name)
            assertEquals(LocalTime(0, 0), today.rows.single().time)
        }

    @Test
    fun `GIVEN an event running over from the first week WHEN the next week loads THEN it is not shown twice`() =
        runTest(testDispatcher) {
            val shift = event("Night shift", "2027-01-13T21:00:00Z", "liam", end = "2027-01-14T05:00:00Z")
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(shift)
            everySuspend { getHouseholdWeek(SECOND_WEEK) } returns week(shift, swimming)

            assertEquals(listOf("Swimming"), opened { onAction(ScheduleAction.LoadNextWeek) }.titles(week = 1))
        }

    @Test
    fun `GIVEN the first week on screen WHEN the end is reached THEN the next week loads below it`() =
        runTest(testDispatcher) {
            val viewModel = opened { onAction(ScheduleAction.LoadNextWeek) }

            assertEquals(listOf("Dinner together", "Clinic run", "Studio jury"), viewModel.titles())
            assertEquals(listOf("Swimming"), viewModel.titles(week = 1))
            assertEquals(NextWeek.Waiting, viewModel.state.nextWeek)
        }

    @Test
    fun `GIVEN the next week on its way WHEN the end is reached again THEN it is asked for once`() =
        runTest(testDispatcher) {
            opened {
                onAction(ScheduleAction.LoadNextWeek)
                onAction(ScheduleAction.LoadNextWeek)
            }

            verifySuspend(VerifyMode.exactly(1)) { getHouseholdWeek(SECOND_WEEK) }
        }

    @Test
    fun `GIVEN the first week on screen WHEN the end is reached THEN the day the next one starts on waits below`() =
        runTest(testDispatcher) {
            val viewModel = opened()

            viewModel.onAction(ScheduleAction.LoadNextWeek)

            assertEquals(
                NextWeek.Loading(DayHeading(DayName.Weekday, ScheduleDate(isoDay = 4, day = 14, month = 1))),
                viewModel.state.nextWeek,
            )
        }

    @Test
    fun `GIVEN the next week failing WHEN the end is reached THEN the first week stays and it says the next didn't load`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(SECOND_WEEK) } throws ServerOfflineException()

            val viewModel = opened { onAction(ScheduleAction.LoadNextWeek) }

            assertEquals(listOf("Dinner together", "Clinic run", "Studio jury"), viewModel.titles())
            assertEquals(NextWeek.Failed(ScheduleDate(isoDay = 3, day = 13, month = 1)), viewModel.state.nextWeek)
            assertEquals(ScheduleStatus.Ready, viewModel.state.status)
        }

    @Test
    fun `GIVEN Liam's chip WHEN it is chosen THEN only events Liam is part of show`() =
        runTest(testDispatcher) {
            val viewModel = opened { onAction(ScheduleAction.ChooseMember("liam")) }

            assertEquals(listOf("Dinner together", "Clinic run"), viewModel.titles())
            assertEquals("Liam", viewModel.state.chosen?.name)
        }

    @Test
    fun `GIVEN a member who shares nothing WHEN their chip is chosen THEN it says they share no calendars`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(jury, liamHas = 0)

            val viewModel = opened { onAction(ScheduleAction.ChooseMember("liam")) }

            assertEquals(true, viewModel.state.sharesNothing)
        }

    @Test
    fun `GIVEN no calendar of your own WHEN your chip is chosen THEN it says nothing is on for you`() =
        runTest(testDispatcher) {
            everySuspend { getCalendar() } returns null
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(clinic, emmaHas = 0)

            val viewModel = opened { onAction(ScheduleAction.ChooseMember("emma")) }

            assertEquals(false, viewModel.state.sharesNothing)
            assertEquals(QuietFor.You, viewModel.quiet().quietFor)
        }

    @Test
    fun `GIVEN a second week with nothing on WHEN it loads THEN it is headed Next week and says nothing is on for anyone`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(SECOND_WEEK) } returns week()

            val quiet = opened { onAction(ScheduleAction.LoadNextWeek) }.quiet(week = 1)

            assertEquals(WeekHeading.NextWeek, quiet.heading)
            assertEquals(QuietFor.Anyone, quiet.quietFor)
            assertEquals(14 to 20, quiet.first.day to quiet.last.day)
        }

    @Test
    fun `GIVEN a third week with nothing on WHEN it loads THEN it is headed by its dates alone`() =
        runTest(testDispatcher) {
            val viewModel = opened { onAction(ScheduleAction.LoadNextWeek) }
            viewModel.onAction(ScheduleAction.LoadNextWeek)
            advanceUntilIdle()

            val quiet = viewModel.quiet(week = 2)

            assertEquals(WeekHeading.Dates, quiet.heading)
            assertEquals(21 to 27, quiet.first.day to quiet.last.day)
        }

    @Test
    fun `GIVEN Liam with nothing on this week WHEN his chip is chosen THEN it says nothing is on for Liam`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(jury)

            val viewModel = opened { onAction(ScheduleAction.ChooseMember("liam")) }

            assertEquals(QuietFor.Member("Liam"), viewModel.quiet().quietFor)
        }

    @Test
    fun `GIVEN nothing of your own on this week WHEN your chip is chosen THEN it says nothing is on for you`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(clinic)

            val viewModel = opened { onAction(ScheduleAction.ChooseMember("emma")) }

            assertEquals(QuietFor.You, viewModel.quiet().quietFor)
        }

    @Test
    fun `GIVEN no calendar connected and nobody sharing WHEN Schedule opens THEN the card still says what the household shares shows below`() =
        runTest(testDispatcher) {
            everySuspend { getCalendar() } returns null
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(emmaHas = 0, liamHas = 0)

            val viewModel = opened()

            assertEquals(true, viewModel.state.offersToConnect)
            assertEquals(ScheduleStatus.Ready, viewModel.state.status)
            assertEquals(QuietFor.Anyone, viewModel.quiet().quietFor)
        }

    @Test
    fun `GIVEN a calendar that couldn't be read WHEN Schedule opens THEN it names the calendar and shows the rest`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(jury, unreadable = listOf(liamsWork))

            val viewModel = opened()

            assertEquals(UnreadCalendars.One("Work", owner = "Liam", isYours = false), viewModel.state.unread)
            assertEquals(listOf("Studio jury"), viewModel.titles())
        }

    @Test
    fun `GIVEN three calendars that couldn't be read WHEN Schedule opens THEN it says how many and shows the rest`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(jury, unreadable = threeUnread)

            val viewModel = opened()

            assertEquals(3, assertIs<UnreadCalendars.Several>(viewModel.state.unread).count)
            assertEquals(false, viewModel.state.namesUnread)
            assertEquals(listOf("Studio jury"), viewModel.titles())
        }

    @Test
    fun `GIVEN several calendars that couldn't be read WHEN See which is tapped THEN it names them by whose they are`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(jury, unreadable = threeUnread)

            val viewModel = opened { onAction(ScheduleAction.ToggleUnreadable) }

            assertEquals(true, viewModel.state.namesUnread)
            assertEquals(
                listOf(UnreadPerson("Emma", listOf("Home")), UnreadPerson("Liam", listOf("Work", "Gym"))),
                assertIs<UnreadCalendars.Several>(viewModel.state.unread).people,
            )
        }

    @Test
    fun `GIVEN the unread calendars named WHEN Hide is tapped THEN only how many stays`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(jury, unreadable = threeUnread)
            val viewModel = opened { onAction(ScheduleAction.ToggleUnreadable) }

            viewModel.onAction(ScheduleAction.ToggleUnreadable)

            assertEquals(false, viewModel.state.namesUnread)
            assertEquals(3, assertIs<UnreadCalendars.Several>(viewModel.state.unread).count)
        }

    @Test
    fun `GIVEN a calendar that couldn't be read in the first week WHEN the next week can't read it either THEN it is counted once`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(jury, unreadable = listOf(liamsWork))
            everySuspend { getHouseholdWeek(SECOND_WEEK) } returns week(unreadable = listOf(liamsWork))

            val viewModel = opened { onAction(ScheduleAction.LoadNextWeek) }

            assertIs<UnreadCalendars.One>(viewModel.state.unread)
        }

    @Test
    fun `GIVEN no calendar that could be read WHEN Schedule opens THEN it says so and offers to try again`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns
                week(emmaHas = 1, liamHas = 2, unreadable = threeUnread)

            val viewModel = opened()

            assertEquals(ScheduleStatus.NoneReadable, viewModel.state.status)
            assertNull(viewModel.state.unread)
            assertEquals(emptyList(), viewModel.state.weeks)
        }

    @Test
    fun `GIVEN no calendar connected WHEN Schedule opens THEN it offers to connect one`() =
        runTest(testDispatcher) {
            everySuspend { getCalendar() } returns null

            val viewModel = opened()

            assertEquals(true, viewModel.state.offersToConnect)
            assertEquals(listOf("Dinner together", "Clinic run", "Studio jury"), viewModel.titles())
        }

    @Test
    fun `GIVEN a calendar connected since WHEN Schedule is refreshed THEN the offer is gone`() =
        runTest(testDispatcher) {
            everySuspend { getCalendar() } returns null
            val viewModel = opened()
            everySuspend { getCalendar() } returns
                CalendarConnection(CalendarProvider.GOOGLE, "emma@example.com", "https://example.com", "Home")

            viewModel.refresh()
            advanceUntilIdle()

            assertEquals(false, viewModel.state.offersToConnect)
        }

    @Test
    fun `GIVEN an unreachable hub WHEN Schedule opens THEN it says so and offers to try again`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } throws ServerOfflineException()

            assertEquals(ScheduleStatus.Unreachable, opened().state.status)
        }

    @Test
    fun `GIVEN a hub that answers badly WHEN Schedule opens THEN it doesn't say the hub can't be reached`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } throws UpstreamGatewayException(500)

            assertEquals(ScheduleStatus.Failed, opened().state.status)
        }

    @Test
    fun `GIVEN a hub that is back WHEN Try again is tapped THEN the week shows`() =
        runTest(testDispatcher) {
            everySuspend { getHouseholdWeek(FIRST_WEEK) } throws ServerOfflineException()
            val viewModel = opened()
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(jury)

            viewModel.onAction(ScheduleAction.Retry)
            advanceUntilIdle()

            assertEquals(listOf("Studio jury"), viewModel.titles())
        }

    @Test
    fun `GIVEN Schedule WHEN your avatar is tapped THEN it opens your profile`() =
        runTest(testDispatcher) {
            val viewModel = opened()

            viewModel.events.test {
                viewModel.onAction(ScheduleAction.OpenProfile)
                assertEquals(ScheduleEvent.Profile, awaitItem())
            }
        }

    @Test
    fun `GIVEN no calendar connected WHEN Connect is tapped THEN it opens the calendar providers`() =
        runTest(testDispatcher) {
            everySuspend { getCalendar() } returns null
            val viewModel = opened()

            viewModel.events.test {
                viewModel.onAction(ScheduleAction.ConnectCalendar)
                assertEquals(ScheduleEvent.ConnectCalendar, awaitItem())
            }
        }

    @Test
    fun `GIVEN Schedule with an event WHEN the event is tapped THEN its details open`() =
        runTest(testDispatcher) {
            val viewModel = opened { onAction(ScheduleAction.OpenEvent("Dinner together", occurrenceStart = null)) }

            val details = viewModel.state.openEvent
            assertEquals("Dinner together", details?.title)
            assertEquals(listOf("Emma", "Liam"), details?.owners?.map { it.name })
        }

    @Test
    fun `GIVEN two dates of a repeating event WHEN the second is tapped THEN its details name that date`() =
        runTest(testDispatcher) {
            val first = Instant.parse("2027-01-07T18:30:00Z")
            val second = Instant.parse("2027-01-09T18:30:00Z")
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns
                week(
                    dinner.copy(occurrenceStart = first),
                    dinner.copy(start = second, end = second, occurrenceStart = second),
                )

            val viewModel = opened { onAction(ScheduleAction.OpenEvent("Dinner together", occurrenceStart = second)) }

            assertEquals(9, viewModel.state.openEvent?.start?.day)
        }

    @Test
    fun `GIVEN an event in the next week WHEN it is tapped THEN its details open`() =
        runTest(testDispatcher) {
            val viewModel = opened { onAction(ScheduleAction.LoadNextWeek) }

            viewModel.onAction(ScheduleAction.OpenEvent("Swimming", occurrenceStart = null))

            assertEquals("Swimming", viewModel.state.openEvent?.title)
        }

    @Test
    fun `GIVEN an event's details open WHEN they are closed THEN Schedule shows without them`() =
        runTest(testDispatcher) {
            val viewModel = opened { onAction(ScheduleAction.OpenEvent("Dinner together", occurrenceStart = null)) }

            viewModel.onAction(ScheduleAction.CloseEvent)

            assertNull(viewModel.state.openEvent)
            assertEquals(listOf("Dinner together", "Clinic run", "Studio jury"), viewModel.titles())
        }

    @Test
    fun `GIVEN an event's details open WHEN Edit is tapped THEN the details close and a chat about the event is asked for`() =
        runTest(testDispatcher) {
            val viewModel = opened { onAction(ScheduleAction.OpenEvent("Dinner together", occurrenceStart = null)) }

            viewModel.events.test {
                viewModel.onAction(ScheduleAction.EditEvent)

                assertEquals(
                    ScheduleEvent.EditInChat(
                        title = "Dinner together",
                        start = LocalEventTime(isoDay = 4, day = 7, month = 1, time = LocalTime(19, 30)),
                    ),
                    awaitItem(),
                )
            }
            assertNull(viewModel.state.openEvent)
        }

    /** Schedule with Edit tapped on dinner, so its chat is open over it. */
    private fun TestScope.inTheChatAboutDinner(before: ScheduleViewModel.() -> Unit = {}): ScheduleViewModel {
        val viewModel = opened(then = before)
        viewModel.onAction(ScheduleAction.OpenEvent("Dinner together", occurrenceStart = null))
        viewModel.onAction(ScheduleAction.EditEvent)
        return viewModel
    }

    private val laterDinner = dinner.copy(start = Instant.parse("2027-01-07T19:30:00Z"))

    private fun ScheduleViewModel.firstTime() =
        assertIs<ScheduleWeek.Days>(state.weeks.first())
            .days
            .first()
            .rows
            .first()
            .time

    @Test
    fun `GIVEN an event moved in the chat Edit opened WHEN the member comes back THEN Schedule shows the new time`() =
        runTest(testDispatcher) {
            val viewModel = inTheChatAboutDinner()
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(laterDinner, clinic, jury)

            viewModel.onResumed()
            advanceUntilIdle()

            assertEquals(LocalTime(20, 30), viewModel.firstTime())
        }

    @Test
    fun `GIVEN back from the chat Edit opened WHEN the events are read again THEN the ones shown stay until the answer`() =
        runTest(testDispatcher) {
            val viewModel = inTheChatAboutDinner()
            val before = viewModel.state

            viewModel.onResumed()

            assertEquals(before, viewModel.state)
        }

    @Test
    fun `GIVEN two weeks on screen and Liam's chip WHEN the member comes back from the chat THEN both weeks are read again for Liam`() =
        runTest(testDispatcher) {
            val viewModel =
                inTheChatAboutDinner {
                    onAction(ScheduleAction.LoadNextWeek)
                    onAction(ScheduleAction.ChooseMember("liam"))
                }
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(clinic, jury)
            everySuspend { getHouseholdWeek(SECOND_WEEK) } returns week(dinner.copy(start = swimming.start), swimming)

            viewModel.onResumed()
            advanceUntilIdle()

            assertEquals(listOf("Clinic run"), viewModel.titles())
            assertEquals(listOf("Dinner together", "Swimming"), viewModel.titles(week = 1))
        }

    @Test
    fun `GIVEN back from the chat with the events still being read WHEN the next week arrives first THEN it isn't lost`() =
        runTest(testDispatcher) {
            val viewModel = inTheChatAboutDinner()
            everySuspend { getHouseholdWeek(FIRST_WEEK) } calls {
                delay(1_000)
                week(laterDinner)
            }
            viewModel.onResumed()

            viewModel.onAction(ScheduleAction.LoadNextWeek)
            advanceUntilIdle()

            assertEquals(listOf("Dinner together"), viewModel.titles())
            assertEquals(listOf("Swimming"), viewModel.titles(week = 1))
        }

    @Test
    fun `GIVEN back from the chat with the event's old details open WHEN the events arrive THEN the details show the new time`() =
        runTest(testDispatcher) {
            val viewModel = inTheChatAboutDinner()
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(laterDinner)
            viewModel.onResumed()

            viewModel.onAction(ScheduleAction.OpenEvent("Dinner together", occurrenceStart = null))
            advanceUntilIdle()

            assertEquals(LocalTime(20, 30), viewModel.state.openEvent?.start?.time)
        }

    @Test
    fun `GIVEN back from the chat with a removed event's details open WHEN the events arrive THEN the details close`() =
        runTest(testDispatcher) {
            val viewModel = inTheChatAboutDinner()
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns week(jury)
            viewModel.onResumed()

            viewModel.onAction(ScheduleAction.OpenEvent("Dinner together", occurrenceStart = null))
            advanceUntilIdle()

            assertNull(viewModel.state.openEvent)
        }

    @Test
    fun `GIVEN an unreachable hub WHEN the member comes back from the chat THEN it says so rather than show the old time`() =
        runTest(testDispatcher) {
            val viewModel = inTheChatAboutDinner()
            everySuspend { getHouseholdWeek(FIRST_WEEK) } throws ServerOfflineException()

            viewModel.onResumed()
            advanceUntilIdle()

            assertEquals(ScheduleStatus.Unreachable, viewModel.state.status)
        }

    @Test
    fun `GIVEN no calendar that can be read any more WHEN the member comes back from the chat THEN it says so`() =
        runTest(testDispatcher) {
            val viewModel = inTheChatAboutDinner()
            everySuspend { getHouseholdWeek(FIRST_WEEK) } returns
                week(emmaHas = 1, liamHas = 2, unreadable = threeUnread)

            viewModel.onResumed()
            advanceUntilIdle()

            assertEquals(ScheduleStatus.NoneReadable, viewModel.state.status)
            assertNull(viewModel.state.unread)
        }

    @Test
    fun `GIVEN midnight passed in the chat WHEN the member comes back THEN the week starts on the new day`() =
        runTest(testDispatcher) {
            val viewModel = inTheChatAboutDinner()
            now = Instant.parse("2027-01-08T09:00:00Z")
            everySuspend { getHouseholdWeek(EventDate(2027, 1, 8)) } returns week(clinic)

            viewModel.onResumed()
            advanceUntilIdle()

            assertEquals(listOf("Clinic run"), viewModel.titles())
        }

    @Test
    fun `GIVEN no chat opened from it WHEN Schedule is shown again THEN its events aren't read again`() =
        runTest(testDispatcher) {
            opened { onResumed() }

            verifySuspend(VerifyMode.exactly(1)) { getHouseholdWeek(FIRST_WEEK) }
        }

    private companion object {
        val FIRST_WEEK = EventDate(2027, 1, 7)
        val SECOND_WEEK = EventDate(2027, 1, 14)
        val liamsWork = UnreadableCalendar("liam", "Work")
        val threeUnread = listOf(liamsWork, UnreadableCalendar("liam", "Gym"), UnreadableCalendar("emma", "Home"))
    }
}
