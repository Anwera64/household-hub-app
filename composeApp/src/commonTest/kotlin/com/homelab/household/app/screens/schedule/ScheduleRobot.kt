package com.homelab.household.app.screens.schedule

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEventBus
import com.homelab.household.app.components.EVENT_DETAILS_SCROLL_TAG
import com.homelab.household.app.components.EVENT_DETAILS_TAG
import com.homelab.household.app.components.SKELETON_GROUP_TAG
import com.homelab.household.app.navigation.AppNavHost
import com.homelab.household.app.navigation.AppScreens
import com.homelab.household.app.navigation.CalendarConnected
import com.homelab.household.app.navigation.Destination
import com.homelab.household.app.navigation.RealAppScreens
import com.homelab.household.app.navigation.StubScreens
import com.homelab.household.app.navigation.StubSession
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.app_name
import com.homelab.household.app.resources.calendar_connect
import com.homelab.household.app.resources.conversation_back
import com.homelab.household.app.resources.event_details_all_day
import com.homelab.household.app.resources.event_details_calendar
import com.homelab.household.app.resources.event_details_day_and_time
import com.homelab.household.app.resources.event_details_edit
import com.homelab.household.app.resources.event_details_notes
import com.homelab.household.app.resources.event_details_only_owner
import com.homelab.household.app.resources.event_details_repeats
import com.homelab.household.app.resources.event_details_times
import com.homelab.household.app.resources.event_details_when
import com.homelab.household.app.resources.event_details_where
import com.homelab.household.app.resources.event_details_whose
import com.homelab.household.app.resources.event_edit_message
import com.homelab.household.app.resources.event_edit_message_all_day
import com.homelab.household.app.resources.memories_month_jan
import com.homelab.household.app.resources.notice_hide
import com.homelab.household.app.resources.notice_see_which
import com.homelab.household.app.resources.notice_unread_member
import com.homelab.household.app.resources.notice_unread_person
import com.homelab.household.app.resources.notice_unread_several
import com.homelab.household.app.resources.notice_unread_yours
import com.homelab.household.app.resources.profile_open
import com.homelab.household.app.resources.schedule_all_day
import com.homelab.household.app.resources.schedule_both
import com.homelab.household.app.resources.schedule_date_long
import com.homelab.household.app.resources.schedule_date_short_weekday
import com.homelab.household.app.resources.schedule_everyone
import com.homelab.household.app.resources.schedule_next_week_failed
import com.homelab.household.app.resources.schedule_none_readable_line
import com.homelab.household.app.resources.schedule_none_readable_title
import com.homelab.household.app.resources.schedule_not_connected
import com.homelab.household.app.resources.schedule_not_connected_line
import com.homelab.household.app.resources.schedule_place_and_owner
import com.homelab.household.app.resources.schedule_quiet_anyone_from_today
import com.homelab.household.app.resources.schedule_shares_nothing_line
import com.homelab.household.app.resources.schedule_shares_nothing_title
import com.homelab.household.app.resources.schedule_this_week
import com.homelab.household.app.resources.schedule_today
import com.homelab.household.app.resources.schedule_try_again
import com.homelab.household.app.resources.schedule_unreachable
import com.homelab.household.app.resources.tool_card_repeat_week_on
import com.homelab.household.app.resources.tool_card_weekday_wed
import com.homelab.household.app.testing.FakeScheduleHub
import com.homelab.household.app.testing.StillTheme
import com.homelab.household.app.testing.TestApp
import com.homelab.household.app.util.SHORT_MONTHS
import com.homelab.household.app.util.SHORT_WEEKDAYS
import com.homelab.household.app.util.WEEKDAYS
import com.homelab.household.data.datasource.local.InMemorySessionStorage
import com.homelab.household.domain.model.EventDate
import com.homelab.household.domain.model.EventMoment
import com.homelab.household.domain.util.runCatchingSafe
import com.homelab.household.presentation.schedule.ScheduleAction
import com.homelab.household.presentation.schedule.ScheduleUiState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Schedule as the person sees it: whose events, on which days, and what is missing from them. */
@OptIn(ExperimentalTestApi::class)
class ScheduleRobot(
    private val test: ComposeUiTest,
    private val outside: ScheduleSurroundings = ScheduleSurroundings(),
) {
    fun seesEvent(title: String) = seesText(title)

    fun doesNotSeeEvent(title: String) {
        test.onAllNodesWithText(title).assertCountEquals(0)
    }

    suspend fun seesToday() = seesText(getString(Res.string.schedule_today))

    suspend fun seesAllDay() = seesText(getString(Res.string.schedule_all_day))

    fun seesTime(time: String) = seesText(time)

    suspend fun seesWhereAndWhose(
        place: String,
        whose: String,
    ) = seesText(getString(Res.string.schedule_place_and_owner, place, whose))

    suspend fun seesItIsBothOfTheirs(place: String) = seesWhereAndWhose(place, getString(Res.string.schedule_both))

    suspend fun seesEveryoneChosen() {
        seesText(getString(Res.string.schedule_everyone))
        test.onNodeWithText(getString(Res.string.schedule_everyone)).assertIsSelected()
    }

    /** A member's chip, by the name on it. */
    fun chooses(name: String) {
        // An event with no place says only whose it is, so the name alone isn't enough to find the chip.
        val chip = hasText(name) and isSelectable()
        test.waitUntilExactlyOneExists(chip, timeoutMillis = WAIT_MILLIS)
        test.onNode(chip).performClick()
    }

    fun scrollsTo(title: String) {
        test.waitUntilExactlyOneExists(hasScrollToNodeAction(), timeoutMillis = WAIT_MILLIS)
        test.onNode(hasScrollToNodeAction()).performScrollToNode(hasAnyDescendant(hasText(title)) or hasText(title))
    }

    /** Scrolls to [title], with the app's name above the list looking just as it did before. */
    suspend fun scrollsBehindTheHeaderTo(title: String) {
        val before = appNamePixels()
        scrollsTo(title)
        assertContentEquals(before, appNamePixels(), "The list shows through the header")
    }

    private suspend fun appNamePixels() =
        test
            .onNodeWithText(getString(Res.string.app_name))
            .captureToImage()
            .toPixelMap()
            .buffer

    suspend fun scrollsToTheEnd() = scrollsTo(getString(Res.string.schedule_try_again))

    /** On its way below the screen, or already on it. */
    fun waitsForEvent(title: String) = scrollsUntilItIsThere(title)

    private fun scrollsUntilItIsThere(text: String) {
        test.waitUntil(timeoutMillis = WAIT_MILLIS) { runCatchingSafe { scrollsTo(text) }.isSuccess }
    }

    /** The day it names depends on today, so it is known here by its Try again under the first week. */
    suspend fun seesTheNextWeekDidNotLoad() {
        scrollsUntilItIsThere(getString(Res.string.schedule_try_again))
        seesText(getString(Res.string.schedule_try_again))
    }

    fun seesDaysArriving() {
        test.onNodeWithTag(SKELETON_GROUP_TAG).assertIsDisplayed()
    }

    suspend fun seesAQuietWeek() = seesText(getString(Res.string.schedule_this_week))

    /** "Nothing on for anyone from today to Wednesday 13 January.", the frame's own week. */
    suspend fun seesNothingOnUntilWednesday13January() =
        seesText(getString(Res.string.schedule_quiet_anyone_from_today, wednesday13January()))

    suspend fun seesSharesNoCalendars(name: String) {
        seesText(getString(Res.string.schedule_shares_nothing_title, name))
        seesText(getString(Res.string.schedule_shares_nothing_line, name))
    }

    suspend fun isOfferedToConnect() {
        seesText(getString(Res.string.schedule_not_connected))
        seesText(getString(Res.string.schedule_not_connected_line))
    }

    suspend fun isNoLongerOfferedToConnect() {
        val offer = hasText(getString(Res.string.schedule_not_connected))
        test.waitUntil(timeoutMillis = WAIT_MILLIS) { test.onAllNodes(offer).fetchSemanticsNodes().isEmpty() }
    }

    suspend fun tapsConnect() = tapsText(getString(Res.string.calendar_connect))

    suspend fun opensTheirProfile() {
        test.onNodeWithContentDescription(getString(Res.string.profile_open)).performClick()
    }

    fun comesBackWithACalendarConnected() = outside.results.sendResult(result = CalendarConnected)

    suspend fun seesOneUnread(
        owner: String,
        calendar: String,
    ) = seesText(getString(Res.string.notice_unread_member, owner, calendar))

    suspend fun seesYoursUnread(calendar: String) = seesText(getString(Res.string.notice_unread_yours, calendar))

    suspend fun seesHowManyUnread(count: Int) = seesText(getString(Res.string.notice_unread_several, count))

    suspend fun tapsSeeWhich() = tapsText(getString(Res.string.notice_see_which))

    suspend fun tapsHide() = tapsText(getString(Res.string.notice_hide))

    suspend fun seesUnreadOf(
        name: String,
        calendars: String,
    ) = seesText(getString(Res.string.notice_unread_person, name, calendars))

    suspend fun doesNotSeeUnreadOf(
        name: String,
        calendars: String,
    ) {
        test.onNodeWithText(getString(Res.string.notice_unread_person, name, calendars)).assertDoesNotExist()
    }

    suspend fun seesNoCalendarCouldBeRead() {
        seesText(getString(Res.string.schedule_none_readable_title))
        seesText(getString(Res.string.schedule_none_readable_line))
        seesText(getString(Res.string.schedule_try_again))
    }

    suspend fun seesTheHubIsUnreachable() = seesText(getString(Res.string.schedule_unreachable))

    suspend fun tapsTryAgain() = tapsText(getString(Res.string.schedule_try_again))

    suspend fun seesNothingLoadedAfterWednesday13January() =
        seesText(getString(Res.string.schedule_next_week_failed, wednesday13January()))

    fun opensEvent(title: String) {
        test.waitUntilExactlyOneExists(hasText(title), timeoutMillis = WAIT_MILLIS)
        test.onNodeWithText(title).performClick()
        test.waitUntil("the details of $title to open", WAIT_MILLIS) {
            test.onAllNodes(inTheDetails(title)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** A row of the open details: "Where", and what it says. */
    suspend fun seesDetail(
        label: StringResource,
        says: String,
    ) {
        test.onNode(inTheDetails(getString(label)) and hasText(says)).assertIsDisplayed()
    }

    suspend fun seesWhere(place: String) = seesDetail(Res.string.event_details_where, place)

    suspend fun seesWhose(names: String) = seesDetail(Res.string.event_details_whose, names)

    suspend fun seesCalendar(name: String) = seesDetail(Res.string.event_details_calendar, name)

    suspend fun seesWhen(
        date: EventDate,
        from: String,
        to: String,
    ) = seesDetail(
        Res.string.event_details_when,
        getString(
            Res.string.event_details_day_and_time,
            dayWords(date),
            getString(Res.string.event_details_times, from, to),
        ),
    )

    suspend fun seesItIsAllDay(date: EventDate) =
        seesDetail(Res.string.event_details_when, getString(Res.string.event_details_all_day, dayWords(date)))

    suspend fun seesItRepeatsWeekly(date: EventDate) =
        seesDetail(
            Res.string.event_details_repeats,
            getString(Res.string.tool_card_repeat_week_on, getString(WEEKDAYS[weekdayOf(date)])),
        )

    suspend fun doesNotSeeItRepeats() = doesNotSeeInTheDetails(Res.string.event_details_repeats)

    suspend fun seesNotes(notes: String) {
        test.onNode(inTheDetails(getString(Res.string.event_details_notes))).assertIsDisplayed()
        test.onNode(inTheDetails(notes)).assertIsDisplayed()
    }

    suspend fun doesNotSeeNotes() = doesNotSeeInTheDetails(Res.string.event_details_notes)

    /** The whole sheet is on the screen, its foot with it. */
    suspend fun seesTheDetailsFitTheScreen() {
        val screen = test.onAllNodes(isRoot()).fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
        val sheet = test.onNodeWithTag(EVENT_DETAILS_TAG).fetchSemanticsNode().boundsInRoot
        assertTrue(sheet.top >= 0f && sheet.bottom <= screen, "The sheet runs off the screen: $sheet of $screen")
        canEdit()
    }

    fun seesTheNoteGoesOn() = assertTrue(noteLeftToScroll() > 0f, "The note should be longer than the sheet")

    fun scrollsTheNoteToItsEnd() {
        test.onNodeWithTag(EVENT_DETAILS_SCROLL_TAG).performTouchInput { repeat(SWIPES) { swipeUp() } }
        test.waitForIdle()
        assertEquals(0f, noteLeftToScroll(), "The end of the note should be in view")
    }

    private fun noteLeftToScroll(): Float {
        val node = test.onNodeWithTag(EVENT_DETAILS_SCROLL_TAG).fetchSemanticsNode()
        val range = node.config[SemanticsProperties.VerticalScrollAxisRange]
        return range.maxValue() - range.value()
    }

    suspend fun canEdit() {
        test.onNode(inTheDetails(getString(Res.string.event_details_edit))).assertIsDisplayed()
    }

    suspend fun editsEvent() {
        test.onNode(inTheDetails(getString(Res.string.event_details_edit))).performClick()
    }

    /** No Edit, and [owner] named as the only one who can. */
    suspend fun cannotEditSinceOnly(owner: String) {
        doesNotSeeInTheDetails(Res.string.event_details_edit)
        test.onNode(inTheDetails(getString(Res.string.event_details_only_owner, owner))).assertIsDisplayed()
    }

    /** By swiping the sheet down, off the screen. */
    fun closesDetails() {
        test.onNodeWithTag(EVENT_DETAILS_TAG).performTouchInput { swipeDown() }
        seesDetailsClosed()
    }

    fun seesDetailsClosed() {
        test.waitUntilDoesNotExist(hasTestTag(EVENT_DETAILS_TAG), timeoutMillis = WAIT_MILLIS)
    }

    /** What Edit asked for, in the chat it opened. */
    suspend fun seesAskedToChange(
        title: String,
        date: EventDate,
        at: String,
    ) = seesText(askedToChange(title, date, at))

    /** By the chat's own arrow, back to Schedule. */
    suspend fun leavesTheChat() {
        test.onNodeWithContentDescription(getString(Res.string.conversation_back)).performClick()
    }

    fun seesEventGone(title: String) {
        test.waitUntilDoesNotExist(hasText(title), timeoutMillis = WAIT_MILLIS)
    }

    private suspend fun doesNotSeeInTheDetails(label: StringResource) {
        test.onNode(inTheDetails(getString(label))).assertDoesNotExist()
    }

    private fun inTheDetails(text: String) = hasText(text) and hasAnyAncestor(hasTestTag(EVENT_DETAILS_TAG))

    private suspend fun wednesday13January() =
        getString(
            Res.string.schedule_date_long,
            getString(Res.string.tool_card_weekday_wed),
            13,
            getString(Res.string.memories_month_jan),
        )

    private fun tapsText(text: String) {
        seesText(text)
        test.onNodeWithText(text).performClick()
    }

    private fun seesText(text: String) {
        test.waitUntilExactlyOneExists(hasText(text), timeoutMillis = WAIT_MILLIS)
        test.onNodeWithText(text).assertIsDisplayed()
    }

    private companion object {
        const val WAIT_MILLIS = 5_000L
        const val SWIPES = 10
    }
}

/** What is around Schedule: where its ways out lead, and the bus the connect flow answers on. */
class ScheduleSurroundings {
    val results = ResultEventBus()
    var profilesOpened = 0
    var connectsOpened = 0

    /** What each Edit asked for, in order. */
    val editsAsked = mutableListOf<String>()
}

/** "I want to change “Dinner together” on Thu 7 Jan at 19:30.", or without the time when it is all day. */
suspend fun askedToChange(
    title: String,
    date: EventDate,
    at: String?,
): String =
    if (at == null) {
        getString(Res.string.event_edit_message_all_day, title, dayWords(date))
    } else {
        getString(Res.string.event_edit_message, title, dayWords(date), at)
    }

/** "Thu 7 Jan" */
private suspend fun dayWords(date: EventDate) =
    getString(
        Res.string.schedule_date_short_weekday,
        getString(SHORT_WEEKDAYS[weekdayOf(date)]),
        date.day,
        getString(SHORT_MONTHS[date.month - 1]),
    )

/** 0 for Monday. */
private fun weekdayOf(date: EventDate) = EventMoment(date.year, date.month, date.day).weekday

@OptIn(ExperimentalTestApi::class)
suspend fun ComposeUiTest.onSchedule(
    outside: ScheduleSurroundings = ScheduleSurroundings(),
    block: suspend ScheduleRobot.() -> Unit,
) {
    ScheduleRobot(this, outside).block()
}

/** What the Schedule tab draws, signed in as Emma, over a hub that answers however the test says. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.scheduleScreen(
    hub: FakeScheduleHub,
    outside: ScheduleSurroundings = ScheduleSurroundings(),
) {
    setContent {
        TestApp(hub.engine, sessionStorage = InMemorySessionStorage().apply { saveTokens("signed-in-token") }) {
            CompositionLocalProvider(LocalResultEventBus provides outside.results) {
                RealAppScreens.Schedule(
                    onProfile = { outside.profilesOpened++ },
                    onConnectCalendar = { outside.connectsOpened++ },
                    onEditEvent = { outside.editsAsked += it },
                    tabs = {},
                )
            }
        }
    }
}

/** The app's own navigation from home, with every screen but Schedule and a chat a stub. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.scheduleInTheApp(
    hub: FakeScheduleHub,
    backStack: SnapshotStateList<NavKey>,
    session: StubSession,
) {
    backStack[0] = Destination.Home
    setContent {
        TestApp(hub.engine, sessionStorage = InMemorySessionStorage().apply { saveTokens("signed-in-token") }) {
            AppNavHost(screens = OnlyScheduleAndItsChatAreReal(), backStack = backStack, session = session)
        }
    }
}

private class OnlyScheduleAndItsChatAreReal : AppScreens by StubScreens() {
    @Composable
    override fun Schedule(
        onProfile: () -> Unit,
        onConnectCalendar: () -> Unit,
        onEditEvent: (firstMessage: String) -> Unit,
        tabs: @Composable () -> Unit,
    ) = RealAppScreens.Schedule(onProfile, onConnectCalendar, onEditEvent, tabs)

    @Composable
    override fun Conversation(
        sessionId: String?,
        firstMessage: String?,
        onBack: () -> Unit,
        onConnectCalendar: () -> Unit,
        onAllMemories: () -> Unit,
        onUnlockSecretChats: (thenSend: Boolean) -> Unit,
    ) = RealAppScreens.Conversation(
        sessionId,
        firstMessage,
        onBack,
        onConnectCalendar,
        onAllMemories,
        onUnlockSecretChats,
    )
}

/** Schedule's content drawn for [state]. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.scheduleContent(
    state: ScheduleUiState,
    onAction: (ScheduleAction) -> Unit = {},
) {
    setContent {
        StillTheme {
            ScheduleContent(state = state, onAction = onAction, tabs = {})
        }
    }
}
