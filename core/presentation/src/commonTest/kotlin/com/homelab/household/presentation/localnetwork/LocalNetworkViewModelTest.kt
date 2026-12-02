package com.homelab.household.presentation.localnetwork

import com.homelab.household.domain.localnetwork.LocalNetworkAccess
import com.homelab.household.domain.localnetwork.LocalNetworkEvent
import com.homelab.household.domain.localnetwork.LocalNetworkGate
import com.homelab.household.domain.localnetwork.LocalNetworkScreen
import com.homelab.household.domain.localnetwork.LocalNetworkStatus
import com.homelab.household.domain.repository.LocalNetworkRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What each tap on the local network screens does: the gate hears it, and what only the phone can
 * do (its own question, its Settings page) goes out as a [LocalNetworkPhoneEvent].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LocalNetworkViewModelTest {
    private class FakeAccess(
        override val readsWithoutAsking: Boolean,
        var answer: LocalNetworkStatus,
    ) : LocalNetworkAccess {
        override suspend fun status(): LocalNetworkStatus = answer
    }

    private class FakeChoices(
        var explained: Boolean = false,
        var stopped: Boolean = false,
    ) : LocalNetworkRepository {
        override fun explained(): Boolean = explained

        override fun markExplained() {
            explained = true
        }

        override fun stoppedAsking(): Boolean = stopped

        override fun stopAsking() {
            stopped = true
        }
    }

    private val hubUnreachable = MutableSharedFlow<Unit>()

    private fun TestScope.gate(
        access: FakeAccess,
        choices: FakeChoices,
    ): LocalNetworkGate =
        LocalNetworkGate(
            access = access,
            choices = choices,
            hasStoredSession = { false },
            hubUnreachable = hubUnreachable,
            scope = backgroundScope,
        )

    /** An Android phone never asked, access off: the explanation is up. */
    private fun TestScope.explaining(choices: FakeChoices = FakeChoices()): LocalNetworkGate =
        gate(FakeAccess(readsWithoutAsking = true, answer = LocalNetworkStatus.Off), choices).also {
            it.onStart()
            runCurrent()
            assertEquals(LocalNetworkScreen.FirstTime, it.screen.value)
        }

    /** Explained before, access off, and a hub call found no route: the cover is up. */
    private suspend fun TestScope.coverUp(
        choices: FakeChoices = FakeChoices(explained = true),
        access: FakeAccess = FakeAccess(readsWithoutAsking = false, answer = LocalNetworkStatus.Off),
    ): LocalNetworkGate =
        gate(access, choices).also {
            it.onStart()
            runCurrent()
            hubUnreachable.emit(Unit)
            runCurrent()
            assertEquals(LocalNetworkScreen.Off, it.screen.value)
        }

    private fun <T> TestScope.collected(events: Flow<T>): List<T> {
        val seen = mutableListOf<T>()
        backgroundScope.launch { events.collect { seen += it } }
        runCurrent()
        return seen
    }

    // The explanation

    @Test
    fun `GIVEN the explanation WHEN the member taps Continue THEN the phone asks before the explanation goes`() =
        runTest {
            val choices = FakeChoices()
            val gate = explaining(choices)
            val viewModel = LocalNetworkViewModel(gate)
            val events = collected(viewModel.events)

            viewModel.onAction(LocalNetworkAction.Continue)
            runCurrent()

            assertEquals(listOf<LocalNetworkPhoneEvent>(LocalNetworkPhoneEvent.Ask(afterExplanation = true)), events)
            assertEquals(LocalNetworkScreen.FirstTime, gate.screen.value)
            assertFalse(choices.explained)
        }

    @Test
    fun `GIVEN the phone asked after the explanation WHEN the member says yes THEN the explanation goes for good`() =
        runTest {
            val choices = FakeChoices()
            val gate = explaining(choices)
            val viewModel = LocalNetworkViewModel(gate)

            viewModel.phoneAnswered(afterExplanation = true, granted = true)
            runCurrent()

            assertEquals(LocalNetworkScreen.Hidden, gate.screen.value)
            assertTrue(choices.explained)
        }

    @Test
    fun `GIVEN the phone asked after the explanation WHEN the member says no THEN the explanation goes and the cover stays quiet`() =
        runTest {
            val choices = FakeChoices()
            val gate = explaining(choices)
            val viewModel = LocalNetworkViewModel(gate)

            viewModel.phoneAnswered(afterExplanation = true, granted = false)
            hubUnreachable.emit(Unit)
            runCurrent()

            assertEquals(LocalNetworkScreen.Hidden, gate.screen.value)
            assertTrue(choices.explained)
        }

    // The cover

    @Test
    fun `GIVEN access is off on screen WHEN the member taps Open settings THEN Settings opens`() =
        runTest {
            val viewModel = LocalNetworkViewModel(coverUp())
            val events = collected(viewModel.events)

            viewModel.onAction(LocalNetworkAction.OpenSettings)
            runCurrent()

            assertEquals(listOf<LocalNetworkPhoneEvent>(LocalNetworkPhoneEvent.OpenSettings), events)
        }

    @Test
    fun `GIVEN access is off on screen WHEN the member taps Open settings THEN the return from Settings checks again`() =
        runTest {
            val gate = coverUp()
            val viewModel = LocalNetworkViewModel(gate)

            viewModel.onAction(LocalNetworkAction.OpenSettings)
            gate.onResumed()

            assertEquals(LocalNetworkScreen.Checking, gate.screen.value)
        }

    @Test
    fun `GIVEN Android can still ask WHEN the member taps Turn it on THEN the phone asks`() =
        runTest {
            val gate = coverUp()
            val viewModel = LocalNetworkViewModel(gate)
            val events = collected(viewModel.events)

            viewModel.onAction(LocalNetworkAction.TurnOn)
            runCurrent()

            assertEquals(listOf<LocalNetworkPhoneEvent>(LocalNetworkPhoneEvent.Ask(afterExplanation = false)), events)
            assertEquals(LocalNetworkScreen.Off, gate.screen.value)
        }

    @Test
    fun `GIVEN the phone asked from the cover WHEN the member says yes THEN the cover goes and they are back on home Wi-Fi`() =
        runTest {
            val gate = coverUp()
            val viewModel = LocalNetworkViewModel(gate)
            val gateEvents = collected(gate.events)

            viewModel.phoneAnswered(afterExplanation = false, granted = true)
            runCurrent()

            assertEquals(LocalNetworkScreen.Hidden, gate.screen.value)
            assertEquals(listOf<LocalNetworkEvent>(LocalNetworkEvent.BackOnWifi), gateEvents)
        }

    @Test
    fun `GIVEN the phone asked from the cover WHEN the member says no THEN the cover goes quietly`() =
        runTest {
            val choices = FakeChoices(explained = true)
            val gate = coverUp(choices)
            val viewModel = LocalNetworkViewModel(gate)
            val gateEvents = collected(gate.events)

            viewModel.phoneAnswered(afterExplanation = false, granted = false)
            runCurrent()

            assertEquals(LocalNetworkScreen.Hidden, gate.screen.value)
            assertEquals(emptyList(), gateEvents)
            assertFalse(choices.stopped)
        }

    @Test
    fun `GIVEN access is off on screen WHEN the member taps Not now THEN the cover goes and nothing goes to the phone`() =
        runTest {
            val choices = FakeChoices(explained = true)
            val gate = coverUp(choices)
            val viewModel = LocalNetworkViewModel(gate)
            val events = collected(viewModel.events)

            viewModel.onAction(LocalNetworkAction.NotNow)
            runCurrent()

            assertEquals(LocalNetworkScreen.Hidden, gate.screen.value)
            assertFalse(choices.stopped)
            assertEquals(emptyList(), events)
        }

    @Test
    fun `GIVEN access is off on screen WHEN the member taps Don't ask again THEN the cover goes for good on this phone`() =
        runTest {
            val choices = FakeChoices(explained = true)
            val gate = coverUp(choices)
            val viewModel = LocalNetworkViewModel(gate)
            val gateEvents = collected(gate.events)

            viewModel.onAction(LocalNetworkAction.DontAskAgain)
            runCurrent()

            assertEquals(LocalNetworkScreen.Hidden, gate.screen.value)
            assertTrue(choices.stopped)
            assertEquals(listOf<LocalNetworkEvent>(LocalNetworkEvent.StoppedAsking), gateEvents)
        }
}
