package com.homelab.household.app.screens.calendarchoose

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.calendar_choose_count
import com.homelab.household.app.resources.calendar_choose_done
import com.homelab.household.app.resources.calendar_choose_editable
import com.homelab.household.app.resources.calendar_choose_failed
import com.homelab.household.app.resources.calendar_choose_private
import com.homelab.household.app.resources.calendar_choose_read_only_note
import com.homelab.household.app.resources.calendar_choose_save_failed
import com.homelab.household.app.resources.calendar_choose_shared
import com.homelab.household.app.resources.calendar_choose_try_again
import com.homelab.household.app.resources.calendar_choose_who_sees
import com.homelab.household.app.testing.FakeMembersHub
import com.homelab.household.app.testing.TestApp
import com.homelab.household.data.datasource.local.InMemorySessionStorage
import org.jetbrains.compose.resources.getString

/** Everything the list of calendars says and does, named as the member would. */
@OptIn(ExperimentalTestApi::class)
class CalendarChooseRobot(
    private val test: ComposeUiTest,
) {
    private fun switchFor(calendar: String): SemanticsMatcher = hasContentDescription(calendar) and isToggleable()

    private fun waitFor(matcher: SemanticsMatcher) =
        test.waitUntilExactlyOneExists(matcher, timeoutMillis = WAIT_MILLIS)

    /** Group titles are drawn in capitals, so they are matched whatever their case. */
    suspend fun seesTheCalendarsTheyCanEdit() {
        waitFor(hasText(getString(Res.string.calendar_choose_editable), ignoreCase = true))
    }

    /** The read-only group, by the note under it that says agents never change these. */
    suspend fun seesTheReadOnlyCalendars() {
        val note = getString(Res.string.calendar_choose_read_only_note)
        waitFor(hasText(note))
        test.onNodeWithText(note).performScrollTo().assertIsDisplayed()
    }

    fun seesItIsRead(calendar: String) {
        waitFor(switchFor(calendar))
        test.onNode(switchFor(calendar)).assertIsOn()
    }

    fun seesItIsNotRead(calendar: String) {
        waitFor(switchFor(calendar))
        test.onNode(switchFor(calendar)).assertIsOff()
    }

    fun turnsOver(calendar: String) {
        waitFor(switchFor(calendar))
        test.onNode(switchFor(calendar)).performScrollTo().performClick()
    }

    /** The Private / Shared choice under [calendar], which a screen reader names after it. */
    private suspend fun sharingFor(calendar: String): SemanticsMatcher =
        hasContentDescription(getString(Res.string.calendar_choose_who_sees, calendar))

    private suspend fun sharingOption(
        calendar: String,
        option: String,
    ): SemanticsMatcher = hasText(option) and hasAnyAncestor(sharingFor(calendar))

    private suspend fun picks(
        calendar: String,
        option: String,
    ) {
        val matcher = sharingOption(calendar, option)
        waitFor(matcher)
        test.onNode(matcher).performScrollTo().performClick()
    }

    private suspend fun seesChosen(
        calendar: String,
        option: String,
    ) {
        val matcher = sharingOption(calendar, option)
        waitFor(matcher)
        test.onNode(matcher).assertIsSelected()
    }

    suspend fun shares(calendar: String) = picks(calendar, getString(Res.string.calendar_choose_shared))

    suspend fun keepsPrivate(calendar: String) = picks(calendar, getString(Res.string.calendar_choose_private))

    suspend fun seesShared(calendar: String) = seesChosen(calendar, getString(Res.string.calendar_choose_shared))

    suspend fun seesPrivate(calendar: String) = seesChosen(calendar, getString(Res.string.calendar_choose_private))

    suspend fun seesTheSharingChoiceNamedAfter(calendar: String) {
        waitFor(sharingFor(calendar))
    }

    suspend fun isOfferedNoSharingFor(calendar: String) {
        waitFor(switchFor(calendar))
        test.onAllNodes(sharingFor(calendar)).assertCountEquals(0)
    }

    suspend fun seesHowManyAreOn(
        on: Int,
        of: Int,
    ) {
        waitFor(hasText(getString(Res.string.calendar_choose_count, on, of)))
    }

    suspend fun isDone() {
        test.onNodeWithText(getString(Res.string.calendar_choose_done)).performClick()
    }

    suspend fun seesTheAccountDidNotAnswer() {
        waitFor(hasText(getString(Res.string.calendar_choose_failed)))
    }

    suspend fun triesAgain() {
        test.onNodeWithText(getString(Res.string.calendar_choose_try_again)).performClick()
    }

    suspend fun seesItCouldNotSave() {
        waitFor(hasText(getString(Res.string.calendar_choose_save_failed)))
    }

    private companion object {
        const val WAIT_MILLIS = 5_000L
    }
}

@OptIn(ExperimentalTestApi::class)
suspend fun ComposeUiTest.onCalendarChoose(block: suspend CalendarChooseRobot.() -> Unit) {
    CalendarChooseRobot(this).block()
}

/** The list of the account's calendars, against [hub]; Done calls [onDone]. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.calendarChooseScreen(
    hub: FakeMembersHub,
    onDone: () -> Unit = {},
) {
    setContent {
        TestApp(hub.engine, sessionStorage = InMemorySessionStorage().apply { saveTokens("signed-in-token") }) {
            CalendarChooseScreen(onBack = {}, onDone = onDone)
        }
    }
}
