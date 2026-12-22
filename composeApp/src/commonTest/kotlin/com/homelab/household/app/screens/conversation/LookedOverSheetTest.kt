package com.homelab.household.app.screens.conversation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.held_done_not_saved
import com.homelab.household.domain.model.HeldFactAnswer
import com.homelab.household.domain.model.ProposalAnswer
import com.homelab.household.presentation.memories.HeldStatus
import com.homelab.household.presentation.memories.LookedOverAction
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Remembered from this chat": the sheet the quiet line opens. */
@OptIn(ExperimentalTestApi::class)
class LookedOverSheetTest {
    private val sheet = LookedOverUiStateProvider().values.first()

    @Test
    fun `GIVEN a looked-over chat WHEN the sheet opens THEN it shows what to check what waits for Liam and what was remembered`() =
        runComposeUiTest {
            lookedOverSheetContent(sheet)

            onLookedOverSheet {
                seesTheTitle(time = "10:52")
                seesToCheck(count = 1)
                sees("Eats fish again since September.")
                seesNoChatNamed("Dinner ideas")
                seesWaitingFor("Liam")
                seesRemembered(count = 2)
                sees("Studio Jury on Friday 17 October, 09:00.")
            }
        }

    @Test
    fun `GIVEN the sheet WHEN Use new X and All memories are tapped THEN each is sent`() =
        runComposeUiTest {
            val actions = mutableListOf<LookedOverAction>()
            lookedOverSheetContent(sheet, onAction = { actions += it })

            onLookedOverSheet {
                usesNew()
                removes("Studio Jury on Friday 17 October, 09:00.")
                opensAllMemories()
            }

            assertEquals(
                listOf(
                    LookedOverAction.Answer("c1", ProposalAnswer.UseNew),
                    LookedOverAction.Remove("r1"),
                    LookedOverAction.AllMemories,
                ),
                actions,
            )
        }

    private val withHeld = LookedOverUiStateProvider().values.first { it.held.isNotEmpty() }
    private val withHeldAnswered =
        LookedOverUiStateProvider().values.first { state -> state.held.any { it.status is HeldStatus.Done } }
    private val dentist = "Sam has a dentist appointment on Monday 23 November at 09:00."

    @Test
    fun `GIVEN a chat with a fact not saved yet WHEN the sheet opens THEN that fact comes first without naming the chat`() =
        runComposeUiTest {
            lookedOverSheetContent(withHeld)

            onLookedOverSheet {
                seesNotSavedYet(count = 1)
                sees(dentist)
                seesNotSavedYetBeforeToCheck()
                seesNoChatNamed("Weekend plans")
            }
        }

    @Test
    fun `GIVEN a fact not saved yet in the sheet WHEN Save is tapped THEN it is sent`() =
        runComposeUiTest {
            val actions = mutableListOf<LookedOverAction>()
            lookedOverSheetContent(withHeld, onAction = { actions += it })

            onLookedOverSheet { saves() }

            assertEquals(listOf<LookedOverAction>(LookedOverAction.HeldAnswer("h1", HeldFactAnswer.Save)), actions)
        }

    @Test
    fun `GIVEN a fact not saved yet in the sheet WHEN Don't save is tapped THEN it is sent`() =
        runComposeUiTest {
            val actions = mutableListOf<LookedOverAction>()
            lookedOverSheetContent(withHeld, onAction = { actions += it })

            onLookedOverSheet { doesNotSave() }

            assertEquals(listOf<LookedOverAction>(LookedOverAction.HeldAnswer("h1", HeldFactAnswer.DontSave)), actions)
        }

    @Test
    fun `GIVEN a held fact in a chat's sheet WHEN it is drawn THEN its card has an outline`() =
        runComposeUiTest {
            lookedOverSheetContent(withHeld)

            onLookedOverSheet { seesOneOutlineAround(dentist) }
        }

    @Test
    fun `GIVEN a change to check in a chat's sheet WHEN it is drawn THEN its card has an outline`() =
        runComposeUiTest {
            lookedOverSheetContent(sheet)

            onLookedOverSheet { seesOneOutlineAround("Eats fish again since September.") }
        }

    @Test
    fun `GIVEN a change waiting for Liam in a chat's sheet WHEN it is drawn THEN its card has an outline`() =
        runComposeUiTest {
            lookedOverSheetContent(sheet)

            onLookedOverSheet { seesOneOutlineAround("Now works late on Fridays.") }
        }

    @Test
    fun `GIVEN a remembered memory in a chat's sheet WHEN it is drawn THEN its card has an outline`() =
        runComposeUiTest {
            lookedOverSheetContent(sheet)

            onLookedOverSheet { seesOneOutlineAround("Studio Jury on Friday 17 October, 09:00.") }
        }

    @Test
    fun `GIVEN a held fact answered in a chat's sheet WHEN it is drawn THEN its row has one outline`() =
        runComposeUiTest {
            lookedOverSheetContent(withHeldAnswered)

            onLookedOverSheet { seesOneOutlineAround(getString(Res.string.held_done_not_saved, dentist)) }
        }

    @Test
    fun `GIVEN a sheet taller than the screen WHEN it draws THEN every row is laid out at once so its height never shifts`() =
        runComposeUiTest {
            lookedOverSheetContent(sheet, height = 300.dp)

            onLookedOverSheet { laysOutEveryRowAtOnce() }
        }

    @Test
    fun `GIVEN every previewed state WHEN it is drawn THEN it settles without failing`() {
        LookedOverUiStateProvider().values.forEach { state ->
            runComposeUiTest {
                lookedOverSheetContent(state)
                waitForIdle()
            }
        }
    }
}
