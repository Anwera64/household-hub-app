package com.homelab.household.app.screens.firstrun

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import com.homelab.household.app.testing.StillTheme
import com.homelab.household.app.testing.runScreenTest
import com.homelab.household.presentation.firstrun.AvatarPalette
import com.homelab.household.presentation.firstrun.FirstRunAction
import com.homelab.household.presentation.firstrun.FirstRunFailure
import com.homelab.household.presentation.firstrun.FirstRunUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * First run with the real stack under it, down to the Ktor client; only the hub is faked.
 * Where `onCreate` and `onSignIn` take the user is `AppNavHostTest`.
 */
@OptIn(ExperimentalTestApi::class)
class FirstRunScreenTest {
    @Test
    fun `GIVEN an empty first run form WHEN create is tapped THEN each missing field says so and nothing is sent`() {
        val hub = FakeFirstRunHub()
        hub.createsTheHousehold()

        runScreenTest {
            firstRunScreen(hub)

            onFirstRun {
                seesTheForm()
                tapsCreate()
                seesTheNameIsMissing()
                seesThePinIsIncomplete()
            }
        }

        assertEquals(0, hub.registrations.size)
    }

    @Test
    fun `GIVEN a hub that creates the household WHEN the name and PIN and colour are filled in and create is tapped THEN they are sent to the hub and the screen hands back`() {
        val hub = FakeFirstRunHub()
        hub.createsTheHousehold()
        var created = 0

        runScreenTest {
            firstRunScreen(hub, onCreate = { created++ })

            onFirstRun {
                typesName("Emma")
                typesPin("482913")
                picksColour(2)
                tapsCreate()
            }
            waitUntil(timeoutMillis = WAIT_MILLIS) { created == 1 }
        }

        val sent = hub.registrations.single()
        assertTrue(sent.contains(""""full_name":"Emma""""), sent)
        assertTrue(sent.contains(""""pin":"482913""""), sent)
        assertTrue(sent.contains(""""avatar_color":"${AvatarPalette.swatches[1]}""""), sent)
    }

    @Test
    fun `GIVEN an unreachable hub WHEN the form is filled in and create is tapped THEN it says the hub did not answer and keeps the name`() {
        val hub = FakeFirstRunHub()
        hub.isOffline()
        var created = 0

        runScreenTest {
            firstRunScreen(hub, onCreate = { created++ })

            onFirstRun {
                typesName("Emma")
                typesPin("482913")
                tapsCreate()
                seesTheHubDidNotAnswer()
                stillSeesTheName("Emma")
            }
        }

        assertEquals(0, created)
    }

    @Test
    fun `GIVEN a hub already set up WHEN the form is filled in and create is tapped THEN it says so and offers sign in instead`() {
        val hub = FakeFirstRunHub()
        hub.isAlreadySetUp()
        var signIn = 0

        runScreenTest {
            firstRunScreen(hub, onSignIn = { signIn++ })

            onFirstRun {
                typesName("Emma")
                typesPin("482913")
                tapsCreate()
                seesTheHubIsAlreadySetUp()
                tapsSignInInstead()
            }
            waitUntil(timeoutMillis = WAIT_MILLIS) { signIn == 1 }
        }

        assertEquals(1, signIn)
    }

    /**
     * On iOS, `KeyboardType.NumberPassword` draws a numeric keypad with no return key, so the
     * PIN field's `ImeAction.Done` has no button to sit on. Tapping the form itself, away from
     * any field, is the only dismissal path iOS offers — so it must clear focus.
     */
    @Test
    fun `GIVEN the first run form with the name focused WHEN the form background is tapped THEN the name loses focus`() {
        val hub = FakeFirstRunHub()
        hub.createsTheHousehold()

        runScreenTest {
            firstRunScreen(hub)

            onFirstRun {
                focusesTheName()
                seesTheNameIsFocused()
                tapsTheFormBackground()
                seesTheNameIsNotFocused()
            }
        }
    }

    @Test
    fun `GIVEN an empty first run form WHEN a name is typed THEN the name is passed on`() =
        runComposeUiTest {
            val actions = mutableListOf<FirstRunAction>()
            firstRunContent(FirstRunUiState(), onAction = { actions += it })

            onFirstRun { typesName("Emma") }

            assertEquals(listOf<FirstRunAction>(FirstRunAction.NameChanged("Emma")), actions)
        }

    @Test
    fun `GIVEN an empty first run form WHEN a PIN is typed THEN the PIN is passed on`() =
        runComposeUiTest {
            val actions = mutableListOf<FirstRunAction>()
            firstRunContent(FirstRunUiState(), onAction = { actions += it })

            onFirstRun { typesPin("482913") }

            assertEquals(listOf<FirstRunAction>(FirstRunAction.PinChanged("482913")), actions)
        }

    @Test
    fun `GIVEN an empty first run form WHEN the second colour is picked THEN that colour is passed on`() =
        runComposeUiTest {
            val actions = mutableListOf<FirstRunAction>()
            firstRunContent(FirstRunUiState(), onAction = { actions += it })

            onFirstRun { picksColour(2) }

            assertEquals(listOf<FirstRunAction>(FirstRunAction.SelectColour(AvatarPalette.swatches[1])), actions)
        }

    @Test
    fun `GIVEN a filled-in first run form WHEN create is tapped THEN create is passed on`() =
        runComposeUiTest {
            val actions = mutableListOf<FirstRunAction>()
            firstRunContent(FirstRunUiState(name = "Emma", pin = "482913"), onAction = { actions += it })

            onFirstRun { tapsCreate() }

            assertEquals(listOf<FirstRunAction>(FirstRunAction.Create), actions)
        }

    @Test
    fun `GIVEN a hub already set up WHEN sign in instead is tapped THEN sign in instead is passed on`() =
        runComposeUiTest {
            val actions = mutableListOf<FirstRunAction>()
            firstRunContent(
                FirstRunUiState(name = "Emma", pin = "482913", failure = FirstRunFailure.AlreadySetUp),
                onAction = { actions += it },
            )

            onFirstRun { tapsSignInInstead() }

            assertEquals(listOf<FirstRunAction>(FirstRunAction.SignInInstead), actions)
        }

    /** Every previewed state draws: the form's own copy is on screen whatever state it's in. */
    @Test
    fun `GIVEN every previewed state WHEN it is drawn THEN the title is there`() {
        val states = FirstRunUiStateProvider().values.toList()
        assertEquals(5, states.size)

        states.forEach { state ->
            runComposeUiTest {
                setContent {
                    StillTheme {
                        FirstRunContent(
                            state = state,
                            onAction = {},
                        )
                    }
                }

                onFirstRun { seesTheTitle() }
            }
        }
    }

    /**
     * The form alone, without its ViewModel, handing each action to [onAction]. What is typed goes
     * back into the fields, the way the ViewModel does, so a field never holds text its state lacks.
     */
    private fun ComposeUiTest.firstRunContent(
        initial: FirstRunUiState,
        onAction: (FirstRunAction) -> Unit,
    ) {
        setContent {
            var state by remember { mutableStateOf(initial) }
            StillTheme {
                FirstRunContent(
                    state = state,
                    onAction = { action ->
                        onAction(action)
                        state = typedInto(state, action)
                    },
                )
            }
        }
    }

    private fun typedInto(
        state: FirstRunUiState,
        action: FirstRunAction,
    ) = when (action) {
        is FirstRunAction.NameChanged -> state.copy(name = action.name)
        is FirstRunAction.PinChanged -> state.copy(pin = action.pin)
        else -> state
    }

    private companion object {
        const val WAIT_MILLIS = 5_000L
    }
}
