package com.homelab.household.app.screens.chats

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import com.homelab.household.presentation.chats.ChatsAction
import com.homelab.household.presentation.chats.ChatsUiState
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Chats list as drawn: every state the canvas has an artboard for, and the ones that look the
 * same on a first glance and must not read the same.
 */
@OptIn(ExperimentalTestApi::class)
class ChatsScreenTest {
    private val provider = ChatsUiStateProvider()

    private fun stateNamed(name: String): ChatsUiState {
        val index = (0 until provider.values.count()).first { provider.getDisplayName(it) == name }
        return provider.values.elementAt(index)
    }

    @Test
    fun `GIVEN the chats list WHEN it is shown THEN each row shows its title and preview and the agent's face`() =
        runComposeUiTest {
            chatsScreen(stateNamed("The list"))

            onChats {
                seesChat("Saturday dinner")
                seesChat("Added. I've let the household know you're both out Saturday evening.")
                seesChat("Jury panel references")
                // Two of the three are the Coordinator's, and the researcher's is its own.
                seesAgentFaces("🏡", count = 2)
                seesAgentFaces("📚", count = 1)
            }
        }

    @Test
    fun `GIVEN chats that moved at different times WHEN the list is shown THEN each row says when in a few letters`() =
        runComposeUiTest {
            chatsScreen(stateNamed("The list"))

            onChats {
                seesChat("10m")
                seesChat("Tue")
                seesChat("12 Oct")
            }
        }

    @Test
    fun `GIVEN a chat last touched in another year WHEN the list is shown THEN its date carries the year`() =
        runComposeUiTest {
            chatsScreen(stateNamed("An agent that is gone"))

            onChats { seesChat("26 Oct 2025") }
        }

    @Test
    fun `GIVEN the chats list WHEN a row is tapped THEN that conversation opens`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatsAction>()
            chatsScreen(stateNamed("The list"), onAction = { actions += it })

            onChats { tapsChat("Saturday dinner") }

            assertEquals(listOf<ChatsAction>(ChatsAction.Open("s-1")), actions)
        }

    @Test
    fun `GIVEN the chats list WHEN text is typed in the search field THEN the text reaches the view model`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatsAction>()
            chatsScreen(stateNamed("The list"), onAction = { actions += it })

            onChats { typesInTheSearch("din") }

            assertEquals(listOf<ChatsAction>(ChatsAction.Search("din")), actions)
        }

    @Test
    fun `GIVEN a search in progress WHEN cancel is tapped THEN the search is cancelled`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatsAction>()
            chatsScreen(stateNamed("Searching"), onAction = { actions += it })

            onChats { tapsCancel() }

            assertEquals(listOf<ChatsAction>(ChatsAction.CancelSearch), actions)
        }

    @Test
    fun `GIVEN a query that matches nothing WHEN the list is shown THEN it names the query and says what search cannot do`() =
        runComposeUiTest {
            chatsScreen(stateNamed("Nothing matched"))

            onChats {
                seesNoMatchesFor("boiler")
                // The footnote is why a miss is not mistaken for a lost chat.
                seesWhatSearchCannotDo()
            }
        }

    @Test
    fun `GIVEN a household that has never chatted WHEN the list is shown and start a chat is tapped THEN the empty state shows and a new chat starts`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatsAction>()
            chatsScreen(stateNamed("Never chatted"), onAction = { actions += it })

            onChats {
                seesNoChatsYet()
                tapsStartAChat()
            }

            assertEquals(listOf<ChatsAction>(ChatsAction.NewChat), actions)
        }

    @Test
    fun `GIVEN a household that has never chatted WHEN the list is shown THEN there is no search field`() =
        runComposeUiTest {
            chatsScreen(stateNamed("Never chatted"))

            onChats { doesNotSeeTheSearch() }
        }

    @Test
    fun `GIVEN an unreachable hub WHEN the list is shown and try again is tapped THEN it says the hub is unreachable and retries`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatsAction>()
            chatsScreen(stateNamed("Hub unreachable"), onAction = { actions += it })

            onChats {
                seesTheHubIsUnreachable()
                doesNotSeeNoChatsYet()
                tapsTryAgain()
            }

            assertEquals(listOf<ChatsAction>(ChatsAction.Retry), actions)
        }

    @Test
    fun `GIVEN a conversation whose agent is gone WHEN the list is shown THEN its row is still drawn`() =
        runComposeUiTest {
            chatsScreen(stateNamed("An agent that is gone"))

            onChats {
                seesChat("Is the 5080 worth it?")
                seesChat("That settles it, thanks")
            }
        }

    @Test
    fun `GIVEN every previewed state WHEN it is drawn THEN the title is there`() {
        provider.values.toList().forEach { state ->
            runComposeUiTest {
                chatsScreen(state)

                onChats { seesTheTitle() }
            }
        }
    }

    @Test
    fun `GIVEN a secret chat while locked WHEN the list is shown THEN its row reads Private conversation`() =
        runComposeUiTest {
            chatsScreen(stateNamed("A locked secret chat"))

            onChats { seesChat("Private conversation") }
        }

    @Test
    fun `GIVEN two locked secret chats WHEN the list is shown THEN the bar counts them and both rows are marked locked`() =
        runComposeUiTest {
            chatsScreen(stateNamed("Secret chats locked"))

            onChats {
                seesSecretChatsLocked(count = 2)
                seesSecretRows(locked = 2, open = 0)
                seesChat("Saturday dinner")
            }
        }

    @Test
    fun `GIVEN locked secret chats WHEN Unlock is tapped on the bar THEN the PIN is asked for`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatsAction>()
            chatsScreen(stateNamed("Secret chats locked"), onAction = { actions += it })

            onChats { tapsUnlock() }

            assertEquals(listOf<ChatsAction>(ChatsAction.UnlockSecretChats), actions)
        }

    @Test
    fun `GIVEN secret chats unlocked WHEN the list is shown THEN their titles show with the secret mark`() =
        runComposeUiTest {
            chatsScreen(stateNamed("Secret chats unlocked"))

            onChats {
                seesSecretChatsUnlocked()
                seesChat("Anniversary surprise")
                seesChat("Thinking about the Lisbon offer")
                seesSecretRows(locked = 0, open = 2)
            }
        }

    @Test
    fun `GIVEN secret chats unlocked WHEN Lock now is tapped THEN they are locked`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatsAction>()
            chatsScreen(stateNamed("Secret chats unlocked"), onAction = { actions += it })

            onChats { tapsLockNow() }

            assertEquals(listOf<ChatsAction>(ChatsAction.LockNow), actions)
        }
}
