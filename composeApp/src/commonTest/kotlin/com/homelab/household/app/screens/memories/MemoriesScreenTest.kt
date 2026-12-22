package com.homelab.household.app.screens.memories

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import com.homelab.household.app.testing.FakeMembersHub
import com.homelab.household.app.testing.runScreenTest
import com.homelab.household.domain.model.WaitingChange
import com.homelab.household.presentation.memories.MemoriesAction
import com.homelab.household.presentation.memories.MemoriesStatus
import com.homelab.household.presentation.memories.MemoriesUiState
import com.homelab.household.presentation.memories.MemoryRow
import com.homelab.household.presentation.memories.MemoryTab
import com.homelab.household.presentation.memories.WaitingRow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The memory page, with the real stack under it; only the hub is faked. */
@OptIn(ExperimentalTestApi::class)
class MemoriesScreenTest {
    private val wait = 5_000L

    private val long =
        "Sam is vegetarian and doesn’t eat fish. He eats eggs and cheese, avoids gelatine, takes oat milk " +
            "in his coffee, and doesn’t like mushrooms or anything very spicy, except his grandmother’s curry."

    private fun household() =
        FakeMembersHub().apply {
            remembers("p1", "Prefers dinner after 20:00 on weekdays.")
            remembers("p2", "Studio Jury on Friday 17 October, 09:00.", expiresAt = "2026-10-17T10:00:00Z")
            remembers("p3", "Is vegetarian, but cooks fish for Liam.", youAsked = true)
            remembers("h1", "Dinner together on Saturday 18 October, 20:00.", household = true)
            remembers("h2", "The boiler service is booked yearly in October.", household = true, mine = false)
            remembers("h3", long, household = true, mine = false)
        }

    @Test
    fun `GIVEN memories WHEN the page opens THEN Yours lists yours with their agent and until and You asked`() {
        runScreenTest {
            memoriesScreen(household())

            onMemories {
                seesTheTitle()
                seesTheTabs(yours = 3, household = 3)
                seesMemory("Prefers dinner after 20:00 on weekdays.")
                seesItWasNotedBy("Coordinator")
                seesUntil(day = 17)
                seesYouAsked()
                canRemove("Prefers dinner after 20:00 on weekdays.")
                doesNotSee("The boiler service is booked yearly in October.")
            }
        }
    }

    @Test
    fun `GIVEN household memories WHEN Household is opened THEN only your own have X and long ones show in full and Secret Mode is noted`() {
        runScreenTest {
            memoriesScreen(household())

            onMemories {
                opensHousehold(count = 3)
                seesMemory("Dinner together on Saturday 18 October, 20:00.")
                canRemove("Dinner together on Saturday 18 October, 20:00.")
                seesMemory("The boiler service is booked yearly in October.")
                cannotRemove("The boiler service is booked yearly in October.")
                seesItWasNotedBy("Liam")
                seesMemory(long)
                seesTheSecretModeNote()
            }
        }
    }

    @Test
    fun `GIVEN a memory WHEN X is tapped THEN it turns into Removed in place and Undo brings it back`() {
        val hub = household()

        runScreenTest {
            memoriesScreen(hub)

            onMemories {
                removes("Prefers dinner after 20:00 on weekdays.")
                seesItRemoved()
                seesTheTabs(yours = 2, household = 3)
            }
            waitUntil(timeoutMillis = wait) { !hub.isRemembered("p1") }

            onMemories {
                undoes()
                seesNothingRemoved()
                seesTheTabs(yours = 3, household = 3)
            }
            waitUntil(timeoutMillis = wait) { hub.isRemembered("p1") }
        }
    }

    @Test
    fun `GIVEN the hub won't remove WHEN X is tapped THEN the memory stays and the page says why`() {
        val hub = household().apply { refusesMemoryRemoval() }

        runScreenTest {
            memoriesScreen(hub)

            onMemories {
                removes("Prefers dinner after 20:00 on weekdays.")
                seesTheRemovalFailed()
                seesNothingRemoved()
                seesMemory("Prefers dinner after 20:00 on weekdays.")
            }
            assertTrue(hub.isRemembered("p1"))
        }
    }

    @Test
    fun `GIVEN changes to check WHEN the page opens THEN a band counts them and opens Changes to check`() {
        val hub =
            household().apply {
                readsAChange("c1", stored = "Is vegetarian.", read = "Eats fish again.")
                readsAChange("c2", stored = "Works late on Thursdays.", read = "Works late on Fridays.")
            }
        var opened = 0

        runScreenTest {
            memoriesScreen(hub, onChangesToCheck = { opened++ })

            onMemories {
                seesTheBand(count = 2)
                opensTheBand()
            }
            waitUntil(timeoutMillis = wait) { opened == 1 }
        }
    }

    @Test
    fun `GIVEN a change and a fact not saved yet WHEN the page opens THEN one band counts both`() {
        val hub =
            household().apply {
                readsAChange("c1", stored = "Is vegetarian.", read = "Eats fish again.")
                holdsAFact("h1", "The household does the big shop on Saturday mornings.", household = true)
            }

        runScreenTest {
            memoriesScreen(hub)

            onMemories { seesTheBandForChangesAndFacts(count = 2) }
        }
    }

    @Test
    fun `GIVEN only a fact not saved yet WHEN the page opens THEN the band says something wasn't saved yet`() {
        val hub = household().apply { holdsAFact("h1", "Sam has a dentist appointment on Monday at 09:00.") }

        runScreenTest {
            memoriesScreen(hub)

            onMemories { seesTheBandForFactsOnly(count = 1) }
        }
    }

    @Test
    fun `GIVEN nothing to check WHEN the page opens THEN there is no band`() {
        runScreenTest {
            memoriesScreen(household())

            onMemories {
                seesTheTitle()
                seesNoBand()
            }
        }
    }

    @Test
    fun `GIVEN nothing is remembered WHEN the page opens THEN it says so`() {
        runScreenTest {
            memoriesScreen(FakeMembersHub())

            onMemories {
                seesTheTabs(yours = 0, household = 0)
                seesNothingRemembered()
            }
        }
    }

    @Test
    fun `GIVEN the hub is down WHEN the page opens THEN it says it can't reach the hub and offers Try again`() {
        val hub = household().apply { isOffline() }

        runScreenTest {
            memoriesScreen(hub)

            onMemories { seesTheHubCannotBeReached() }
            assertFalse(hub.requests.any { it.contains("restore") })
        }
    }

    @Test
    fun `GIVEN every previewed state WHEN it is drawn THEN it settles without failing`() {
        MemoriesUiStateProvider().values.forEach { state ->
            runComposeUiTest {
                memoriesContent(state)
                waitForIdle()
            }
        }
    }

    // ---- remember over Liam's memory: held until he picks (slice 5 PR 6) --------------------------

    private val november = "The boiler service moved to November this year."

    private fun waitingOnLiam() = household().apply { waitsOnLiam("p-boiler", november, storedId = "h2") }

    @Test
    fun `GIVEN a sentence waiting on Liam WHEN Household is opened THEN it shows beside his memory once and says agents keep his`() {
        runScreenTest {
            memoriesScreen(waitingOnLiam())

            onMemories {
                opensHousehold(count = 3)
                seesItWaitsOn("Liam", stored = "The boiler service is booked yearly in October.", mine = november)
            }
        }
    }

    @Test
    fun `GIVEN a sentence waiting on Liam WHEN X is tapped THEN it is withdrawn at once and Undo puts it back`() {
        val hub = waitingOnLiam()
        runScreenTest {
            memoriesScreen(hub)

            onMemories {
                opensHousehold(count = 3)
                withdraws(november)
                seesItWithdrawn()
            }
            waitUntil(timeoutMillis = wait) { !hub.isWaiting("p-boiler") }

            onMemories { undoes() }
            waitUntil(timeoutMillis = wait) { hub.isWaiting("p-boiler") }
        }
    }

    @Test
    fun `GIVEN Liam asked an agent to remember something WHEN Emma sees it THEN it doesn't say You asked`() {
        val hub =
            FakeMembersHub().apply {
                remembers("h9", "Liam takes the bins out on Tuesdays.", household = true, mine = false, youAsked = true)
            }
        runScreenTest {
            memoriesScreen(hub)

            onMemories {
                opensHousehold(count = 1)
                seesMemory("Liam takes the bins out on Tuesdays.")
                doesNotSeeYouAsked()
            }
        }
    }

    private fun withEvents() =
        FakeMembersHub().apply {
            remembers("p1", "Prefers dinner after 20:00 on weekdays.")
            remembers(
                "h1",
                "Studio jury",
                household = true,
                expiresAt = "2026-10-25T00:00:00Z",
                eventStartsAt = "2026-10-24T00:00:00Z",
                timeFromEvent = "all_day",
                movedFrom = "2026-10-23T00:00:00Z",
            )
            remembers(
                "h2",
                "Boiler service",
                household = true,
                mine = false,
                eventStartsAt = "2026-10-31T00:00:00Z",
                timeFromEvent = "all_day",
                movedFrom = "2026-10-30T00:00:00Z",
            )
        }

    @Test
    fun `GIVEN a memory rebuilt from its moved event WHEN Household is opened THEN it shows the event's day and that it moved`() {
        runScreenTest {
            memoriesScreen(withEvents())

            onMemories {
                opensHousehold(count = 2)
                seesMemory("Studio jury on Saturday 24 October.")
                seesItMoved()
                seesMemory("Boiler service on Saturday 31 October.")
                seesItMoved(speaker = "Liam")
            }
        }
    }

    @Test
    fun `GIVEN memories that never moved WHEN the page opens THEN no moved line shows`() {
        runScreenTest {
            memoriesScreen(household())

            onMemories {
                seesMemory("Prefers dinner after 20:00 on weekdays.")
                seesNothingMoved()
            }
        }
    }

    // ---- what each tap sends, drawn from a previewed state --------------------------------------

    private val provider = MemoriesUiStateProvider()

    private fun stateNamed(name: String) =
        provider.values.elementAt((0 until provider.values.count()).first { provider.getDisplayName(it) == name })

    @Test
    fun `GIVEN your memories WHEN X is tapped on one THEN it asks to remove that one`() {
        runScreenTest {
            val actions = mutableListOf<MemoriesAction>()
            memoriesContent(stateNamed("Yours"), onAction = { actions += it })

            onMemories { removes("Prefers dinner after 20:00 on weekdays.") }

            assertEquals(listOf<MemoriesAction>(MemoriesAction.Remove("p1")), actions)
        }
    }

    @Test
    fun `GIVEN a removed memory WHEN Undo is tapped THEN it asks to bring that one back`() {
        runScreenTest {
            val actions = mutableListOf<MemoriesAction>()
            memoriesContent(stateNamed("One removed, with Undo"), onAction = { actions += it })

            onMemories { undoes() }

            assertEquals(listOf<MemoriesAction>(MemoriesAction.Undo("p2")), actions)
        }
    }

    @Test
    fun `GIVEN Yours open WHEN Household is tapped THEN it asks for the Household tab`() {
        runScreenTest {
            val actions = mutableListOf<MemoriesAction>()
            memoriesContent(stateNamed("Yours"), onAction = { actions += it })

            onMemories { opensHousehold(count = 3) }

            assertEquals(listOf<MemoriesAction>(MemoriesAction.SelectTab(MemoryTab.Household)), actions)
        }
    }

    @Test
    fun `GIVEN changes to check WHEN the band is tapped THEN it asks for Changes to check`() {
        runScreenTest {
            val actions = mutableListOf<MemoriesAction>()
            memoriesContent(stateNamed("Changes to check"), onAction = { actions += it })

            onMemories { opensTheBand() }

            assertEquals(listOf<MemoriesAction>(MemoriesAction.ChangesToCheck), actions)
        }
    }

    // ---- a row added at the top while the page is open ------------------------------------------

    private val template = stateNamed("Yours").yours.first()

    private fun memory(content: String) = template.copy(item = template.item.copy(id = content, content = content))

    /** More than fits on the screen, or nothing could be out of view. */
    private val many = (1..40).map { memory("Memory number $it.") }

    @Test
    fun `GIVEN Memories at the top of its list WHEN a memory is added above the first THEN the new one is in view`() {
        runScreenTest(effectContext = StandardTestDispatcher()) {
            var state by mutableStateOf(MemoriesUiState(status = MemoriesStatus.Ready, yours = many))
            memoriesContent({ state })
            waitForIdle()

            state = state.copy(yours = listOf(memory("Just saved.")) + many)
            waitForIdle()

            onMemories { seesInView("Just saved.") }
        }
    }

    @Test
    fun `GIVEN the Household tab at the top of its list WHEN a change starts waiting THEN its card is in view`() {
        runScreenTest(effectContext = StandardTestDispatcher()) {
            var state by mutableStateOf(
                MemoriesUiState(status = MemoriesStatus.Ready, tab = MemoryTab.Household, household = many),
            )
            memoriesContent({ state })
            waitForIdle()

            state = state.copy(waiting = listOf(waitingOn(many.last())), household = many.dropLast(1))
            waitForIdle()

            onMemories { seesInView(november) }
        }
    }

    @Test
    fun `GIVEN Memories scrolled down WHEN a memory is added at the top THEN the memory being read stays where it was`() {
        runScreenTest(effectContext = StandardTestDispatcher()) {
            var state by mutableStateOf(MemoriesUiState(status = MemoriesStatus.Ready, yours = many))
            memoriesContent({ state })
            onMemories {
                scrollsDownTo("Memory number 20.")
                val before = placeOf("Memory number 20.")

                state = state.copy(yours = listOf(memory("Just saved.")) + many)
                waitForIdle()

                assertEquals(before, placeOf("Memory number 20."))
            }
        }
    }

    private fun waitingOn(stored: MemoryRow) =
        WaitingRow(
            change =
                WaitingChange(
                    id = "waiting",
                    content = november,
                    agentName = stored.item.agentName,
                    createdAt = stored.item.createdAt,
                    expiresAt = null,
                    answererName = "Liam",
                    stored = stored.item,
                ),
            age = stored.age,
            stored = stored,
        )
}
