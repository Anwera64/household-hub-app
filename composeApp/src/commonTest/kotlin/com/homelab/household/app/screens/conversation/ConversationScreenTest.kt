package com.homelab.household.app.screens.conversation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.conversation_reload_failed
import com.homelab.household.app.resources.conversation_reload_unreachable
import com.homelab.household.app.resources.conversation_retry_answer_failed
import com.homelab.household.app.resources.conversation_retry_answer_unreachable
import com.homelab.household.app.resources.conversation_secret_failed
import com.homelab.household.app.resources.conversation_secret_unreachable
import com.homelab.household.app.resources.conversation_start_failed
import com.homelab.household.app.resources.conversation_start_unreachable
import com.homelab.household.app.resources.conversation_undo_automatic_failed
import com.homelab.household.app.resources.conversation_undo_automatic_unreachable
import com.homelab.household.domain.model.AnswerPart
import com.homelab.household.domain.model.ChatMessage
import com.homelab.household.domain.model.ConversationSession
import com.homelab.household.domain.model.EventMoment
import com.homelab.household.domain.model.EventRepeat
import com.homelab.household.domain.model.EventScope
import com.homelab.household.domain.model.HubTool
import com.homelab.household.domain.model.MessageRole
import com.homelab.household.domain.model.ProposalDetails
import com.homelab.household.domain.model.RepeatChange
import com.homelab.household.domain.model.RepeatEvery
import com.homelab.household.domain.model.ToolAction
import com.homelab.household.domain.model.ToolFailureReason
import com.homelab.household.domain.model.ToolSummary
import com.homelab.household.presentation.chatsession.ChatProblem
import com.homelab.household.presentation.chatsession.ChatSessionAction
import com.homelab.household.presentation.chatsession.ChatSessionUiState
import com.homelab.household.presentation.chatsession.SecretOffer
import com.homelab.household.presentation.chatsession.SecretPart
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A conversation, in each of the four ways a turn can end.
 *
 * The distinction these are all about: what failed, and therefore what is offered. A question that
 * never arrived is re-sent; an answer that never finished is asked for again; an answer still
 * being written is waited for and is not a failure at all.
 */
@OptIn(ExperimentalTestApi::class)
class ConversationScreenTest {
    private val provider = ConversationUiStateProvider()

    private fun stateNamed(name: String): ChatSessionUiState {
        val index = (0 until provider.values.count()).first { provider.getDisplayName(it) == name }
        return provider.values.elementAt(index)
    }

    @Test
    fun `GIVEN a new chat WHEN the conversation is shown THEN it greets the member with the agent's tagline and name`() =
        runComposeUiTest {
            conversationScreen(stateNamed("New chat"))

            onConversation {
                seesGreeting("Emma")
                seesTagline("Schedules, meals, keeping the week straight.")
                seesAgent("Home Coordinator")
            }
        }

    @Test
    fun `GIVEN a chat that was looked over WHEN drawn THEN the line sits after the last message read and a tap opens what it remembered`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("Looked over"), onAction = { actions += it })

            onConversation {
                seesTheLookedOverLine(remembered = 2, toCheck = 1, time = "10:52")
                val line = boundsOfTheLookedOverLine()
                assertTrue(boundsOfWords("The panel review is tomorrow at 14:30.").bottom <= line.top)
                assertTrue(line.bottom <= boundsOfWords("And what about Friday?").top)
                assertTrue(line.bottom - line.top >= 48.dp)
                tapsTheLookedOverLine()
            }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.OpenLookedOver), actions)
        }

    @Test
    fun `GIVEN a look-over with a change and a fact not saved yet WHEN drawn THEN the line counts 2 to check`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Looked over, one held"))

            onConversation { seesTheLookedOverLine(remembered = 2, toCheck = 2, time = "10:52") }
        }

    @Test
    fun `GIVEN a look-over that only held a fact WHEN the line is tapped THEN it opens the sheet`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("Looked over, only held"), onAction = { actions += it })

            onConversation {
                seesTheLookedOverLineToCheck(toCheck = 1, time = "10:52")
                tapsTheLookedOverLine()
            }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.OpenLookedOver), actions)
        }

    @Test
    fun `GIVEN a look-over that kept nothing WHEN drawn THEN the line says nothing new and opens nothing`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("Looked over, nothing new"), onAction = { actions += it })

            onConversation {
                seesNothingNewAt("10:52")
                tapsTheLookedOverLine()
            }

            assertEquals(emptyList(), actions)
        }

    @Test
    fun `GIVEN a question that never reached the hub WHEN retry is tapped THEN the bubble is marked not sent and the question is sent again`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("Never reached the hub"), onAction = { actions += it })

            onConversation {
                seesNotSent()
                tapsRetry()
            }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.Retry("m-3")), actions)
        }

    @Test
    fun `GIVEN a stream that dropped WHEN the conversation is shown THEN the half answer stays and it says it is reconnecting`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Stream dropped, reconnecting"))

            onConversation {
                // The words that had arrived stay put; the indicator sits where they stopped.
                seesWords("so if the boards aren't", partly = true)
                seesReconnecting()
                seesComposerWaiting()
            }
        }

    @Test
    fun `GIVEN a stream that dropped WHEN the conversation is shown THEN the question is not marked as not sent and no retry is offered`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Stream dropped, reconnecting"))

            onConversation {
                // It arrived. Saying otherwise is what sent people into duplicate sends.
                doesNotSeeNotSent()
                doesNotSeeRetry()
            }
        }

    @Test
    fun `GIVEN an answer still being written after a minute WHEN the conversation is shown THEN the composer says you can leave and no try again is offered`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Still working after a minute"))

            onConversation {
                seesStillWorking()
                seesComposerSaysYouCanLeave()
                // Not a failure: nothing here offers to do it again.
                doesNotSeeTryAgain()
            }
        }

    @Test
    fun `GIVEN an answer that failed WHEN try again is tapped THEN the failure says the question arrived and a fresh answer is asked for`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("The answer failed"), onAction = { actions += it })

            onConversation {
                seesAnswerFailed()
                seesTheQuestionArrived()
                tapsTryAgain()
            }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.TryAgain), actions)
        }

    @Test
    fun `GIVEN an agent that could not be reached WHEN try again is tapped THEN it says the agent may be switched off and asks again`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("The agent couldn't be reached"), onAction = { actions += it })

            onConversation {
                seesAgentUnreachable()
                seesItMayBeSwitchedOff()
                tapsTryAgain()
            }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.TryAgain), actions)
        }

    @Test
    fun `GIVEN a chat that couldn't reach the hub WHEN it is shown THEN it says so with Try again and no new-chat greeting or composer`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Couldn't load, hub unreachable"))

            onConversation {
                seesHubUnreachable()
                seesTryAgain()
                seesNoGreeting("Emma")
                seesNoComposer()
                doesNotSeeAgent("Home Coordinator")
            }
        }

    @Test
    fun `GIVEN a chat the hub failed to load WHEN it is shown THEN it says it couldn't load with Try again`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Couldn't load, hub failed"))

            onConversation {
                seesChatCouldNotLoad()
                seesTryAgain()
                seesNoComposer()
            }
        }

    @Test
    fun `GIVEN a chat that couldn't load WHEN Try again is tapped THEN the reload is asked for`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("Couldn't load, hub unreachable"), onAction = { actions += it })

            onConversation { tapsTryAgain() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.ReloadChat), actions)
        }

    @Test
    fun `GIVEN an answer being written and text in the composer WHEN send is tapped THEN nothing is sent`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Stream dropped, reconnecting").copy(composerText = "and another thing"),
                onAction = { actions += it },
            )

            onConversation { tapsSend() }

            // A second send would answer 409; the placeholder says so instead of failing at it.
            assertEquals(emptyList(), actions)
        }

    @Test
    fun `GIVEN a finished exchange and text in the composer WHEN send is tapped THEN the text is sent`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("A finished exchange").copy(composerText = "And Saturday?"),
                onAction = { actions += it },
            )

            onConversation { tapsSend() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.Send("And Saturday?")), actions)
        }

    @Test
    fun `GIVEN an answer being written and text in the composer WHEN the keyboard send key is pressed THEN nothing is sent`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Stream dropped, reconnecting").copy(composerText = "and another thing"),
                onAction = { actions += it },
            )

            onConversation { pressesSendOnTheKeyboard() }

            // Otherwise Enter would be a way round the rule the send button obeys.
            assertEquals(emptyList(), actions)
        }

    @Test
    fun `GIVEN a finished exchange and text in the composer WHEN the keyboard send key is pressed THEN the text is sent`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("A finished exchange").copy(composerText = "And Saturday?"),
                onAction = { actions += it },
            )

            onConversation { pressesSendOnTheKeyboard() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.Send("And Saturday?")), actions)
        }

    /**
     * iOS has no back button to hide the keyboard, and the composer's return key sends. Tapping the
     * conversation, away from the composer, is how Messages lets it go, so it must clear focus.
     */
    @Test
    fun `GIVEN the composer focused WHEN the transcript is tapped THEN the keyboard goes away`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A finished exchange"))

            onConversation {
                tapsTheComposer()
                seesTheComposerFocused()
                tapsWordsAwayFromTheComposer("The panel review is tomorrow at 14:30.")

                seesTheComposerNotFocused()
            }
        }

    @Test
    fun `GIVEN the composer focused in a new chat WHEN the greeting is tapped THEN the keyboard goes away`() =
        runComposeUiTest {
            conversationScreen(stateNamed("New chat"))

            onConversation {
                tapsTheComposer()
                seesTheComposerFocused()
                tapsWordsAwayFromTheComposer("Evening, Emma")

                seesTheComposerNotFocused()
            }
        }

    /** Dragging the transcript to read back is the other way Messages hides the keyboard. */
    @Test
    fun `GIVEN the composer focused WHEN the transcript is dragged THEN the keyboard goes away`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A long answer arriving"))

            onConversation {
                tapsTheComposer()
                seesTheComposerFocused()
                dragsTheTranscriptDown()

                seesTheComposerNotFocused()
            }
        }

    /** The screen following an answer as it arrives is not you scrolling: typing carries on. */
    @Test
    fun `GIVEN the composer focused WHEN an answer arriving scrolls the transcript THEN the keyboard stays`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A long answer arriving"))

            onConversation { tapsTheComposer() }
            waitForIdle()

            onConversation { seesTheComposerFocused() }
        }

    @Test
    fun `GIVEN a new chat that couldn't start because the hub is unreachable WHEN it is shown THEN it says so and the composer keeps the text`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("New chat").copy(
                    composerText = "Hi",
                    problem = ChatProblem.StartChat(unreachable = true),
                ),
            )

            onConversation {
                // Silence here is what made a failed send look like nothing happening at all.
                seesError(getString(Res.string.conversation_start_unreachable))
                seesComposerHolding("Hi")
            }
        }

    @Test
    fun `GIVEN a new chat that the hub refused to start WHEN it is shown THEN it says the chat didn't start and the composer keeps the text`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("New chat").copy(
                    composerText = "Hi",
                    problem = ChatProblem.StartChat(unreachable = false),
                ),
            )

            onConversation {
                seesError(getString(Res.string.conversation_start_failed))
                seesComposerHolding("Hi")
            }
        }

    @Test
    fun `GIVEN Try again can't reach the hub WHEN the conversation is shown THEN it says the answer wasn't asked for again`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("A finished exchange").copy(problem = ChatProblem.RetryAnswer(unreachable = true)),
            )

            onConversation { seesError(getString(Res.string.conversation_retry_answer_unreachable)) }
        }

    @Test
    fun `GIVEN Try again fails at the hub WHEN the conversation is shown THEN it says the answer wasn't asked for again`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("A finished exchange").copy(problem = ChatProblem.RetryAnswer(unreachable = false)),
            )

            onConversation { seesError(getString(Res.string.conversation_retry_answer_failed)) }
        }

    @Test
    fun `GIVEN Undo on an automatic write can't reach the hub WHEN the conversation is shown THEN it says it couldn't undo`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("A finished exchange").copy(problem = ChatProblem.UndoAutomatic(unreachable = true)),
            )

            onConversation { seesError(getString(Res.string.conversation_undo_automatic_unreachable)) }
        }

    @Test
    fun `GIVEN Undo on an automatic write fails at the hub WHEN the conversation is shown THEN it says it couldn't undo`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("A finished exchange").copy(problem = ChatProblem.UndoAutomatic(unreachable = false)),
            )

            onConversation { seesError(getString(Res.string.conversation_undo_automatic_failed)) }
        }

    @Test
    fun `GIVEN Secret Mode can't reach the hub WHEN the conversation is shown THEN it says Secret Mode didn't change`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("A finished exchange").copy(problem = ChatProblem.ToggleSecret(unreachable = true)),
            )

            onConversation { seesError(getString(Res.string.conversation_secret_unreachable)) }
        }

    @Test
    fun `GIVEN Secret Mode fails at the hub WHEN the conversation is shown THEN it says Secret Mode didn't change`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("A finished exchange").copy(problem = ChatProblem.ToggleSecret(unreachable = false)),
            )

            onConversation { seesError(getString(Res.string.conversation_secret_failed)) }
        }

    @Test
    fun `GIVEN a refresh can't reach the hub WHEN the conversation is shown THEN it says the chat didn't refresh`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("A finished exchange").copy(problem = ChatProblem.Reload(unreachable = true)),
            )

            onConversation { seesError(getString(Res.string.conversation_reload_unreachable)) }
        }

    @Test
    fun `GIVEN a refresh fails at the hub WHEN the conversation is shown THEN it says the chat didn't refresh`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("A finished exchange").copy(problem = ChatProblem.Reload(unreachable = false)),
            )

            onConversation { seesError(getString(Res.string.conversation_reload_failed)) }
        }

    /**
     * The silence between sending and the first word, which is the longest in the app: a model
     * being loaded into memory, or one that thinks before it writes. It used to be an empty bubble
     * and nothing else, which reads as nothing having happened at all.
     */
    @Test
    fun `GIVEN an answer before its first word WHEN the conversation is shown THEN it shows the thinking dots and says it is thinking`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Thinking, before the first word"))

            onConversation {
                seesThinkingDots()
                seesThinking()
            }
        }

    /** A cold model loads for 10 to 55 s before the turn can start, and the screen says why (homelab#275). */
    @Test
    fun `GIVEN the agent's model loading WHEN the conversation is shown THEN the dots say the agent is waking up`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Waking up, before the model is loaded"))

            onConversation {
                seesThinkingDots()
                seesWakingUp("Home Coordinator")
            }
        }

    @Test
    fun `GIVEN the agent's model loading and no agent name WHEN the conversation is shown THEN the dots say thinking`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Waking up, before the model is loaded").copy(agentName = ""))

            onConversation {
                seesThinkingDots()
                seesThinking()
            }
        }

    @Test
    fun `GIVEN a model already in memory WHEN the conversation is shown before the first word THEN nothing says it is waking up`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Thinking, before the first word"))

            onConversation { doesNotSeeWakingUp("Home Coordinator") }
        }

    @Test
    fun `GIVEN an answer that has started WHEN the conversation is shown THEN the words show and the thinking dots do not`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Answering"))

            onConversation {
                // Words are their own sign that something is happening; two at once is noise.
                doesNotSeeThinkingDots()
                seesWords("Three things, in order of how much", partly = true)
            }
        }

    // ---- a turn you can watch ----------------------------------------------

    @Test
    fun `GIVEN a finished exchange WHEN the conversation is shown THEN the newest question says it was sent`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A finished exchange"))

            onConversation { seesSent() }
        }

    /**
     * The check beside "Sent", seen by day and at night.
     *
     * The canvas drew it and the first build left it out, which on a dark phone read as a glyph
     * that had vanished. Measured from the rendered pixels rather than read off the code: 3:1 is
     * the floor for a graphic that carries meaning.
     */
    @Test
    fun `GIVEN a finished exchange by day and at night WHEN the sent check is measured THEN its contrast is at least 3 to 1 in both`() {
        listOf(false, true).forEach { night ->
            runComposeUiTest {
                conversationScreen(stateNamed("A finished exchange"), darkTheme = night)

                onConversation {
                    val contrast = contrastOfTheSentCheck()

                    val theme = if (night) "at night" else "by day"
                    assertTrue(contrast >= 3.0, "the check reads at only $contrast:1 $theme")
                }
            }
        }
    }

    @Test
    fun `GIVEN a question that never reached the hub WHEN the conversation is shown THEN it does not say sent`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Never reached the hub"))

            onConversation { doesNotSeeSent() }
        }

    @Test
    fun `GIVEN an answer before its first word WHEN the conversation is shown THEN the composer says it is waiting`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Thinking, before the first word"))

            // It used to keep its idle words while refusing every send, which read as broken.
            onConversation { seesComposerWaiting() }
        }

    /**
     * A model's thoughts stream far faster than anyone reads, so showing them was a blur of
     * letters. The screen says it is thinking, and nothing more.
     */
    @Test
    fun `GIVEN a model thinking out loud WHEN the conversation is shown THEN only the thinking status shows and not its thoughts`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Thinking out loud"))

            onConversation {
                seesThinkingDots()
                seesThinking()
                doesNotSeeWords("the user is asking", partly = true)
                doesNotSeeWords("list the events in order", partly = true)
            }
        }

    @Test
    fun `GIVEN a tool running WHEN the conversation is shown THEN the tool is named in words and its internal name is hidden`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Using a tool"))

            onConversation {
                seesCheckingYourCalendar()
                seesThought(3)
                doesNotSeeWords("calendar_read", partly = true)
            }
        }

    /** Issue #33: the tool line used to sit above the whole answer. */
    @Test
    fun `GIVEN an answer being written with text then a tool then text WHEN drawn THEN the tool line sits between the two stretches`() =
        runComposeUiTest {
            conversationScreen(stateNamed("The answer arrives, a tool between its words"))

            onConversation {
                val thought = boundsOfThought(4)
                val before = boundsOfWords("Let me check your calendar.")
                val tool = boundsOfCalendarChecked()
                val after = boundsOfWords("Tomorrow's fairly light", partly = true)
                assertTrue(thought.top < before.top, "the thinking came first")
                assertTrue(before.bottom <= tool.top, "the tool ran after the first words")
                assertTrue(tool.bottom <= after.top, "and before the rest")
            }
        }

    /** #40: a search says what it looked for, a read names its page, a blocked read says why. */
    @Test
    fun `GIVEN an answer being researched WHEN drawn THEN each step says what it found or why not`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Researching: a search, a page read and one blocked"))

            onConversation {
                seesSearched("Hong Kong press freedom", results = 2)
                seesRead("Hong Kong: press freedom index", host = "rsf.org")
                seesCouldNotReadBecauseItBlocks("scmp.com")
                doesNotSeeReadAPage()
            }
        }

    /** #40: a run of steps is labelled with what it did; a single step is not folded at all. */
    @Test
    fun `GIVEN a finished answer with steps between its text WHEN drawn THEN each run shows where it happened and says what it did`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A finished answer, its steps folded"))

            onConversation {
                val first = boundsOfThought(4)
                val before = boundsOfWords("Let me check your calendar.")
                val second = boundsOfCalendarChecked()
                val after = boundsOfWords("Tomorrow's fairly light. Nothing in the evening.")
                assertTrue(first.bottom <= before.top, "a single step shows as it is")
                assertTrue(before.bottom <= second.top)
                assertTrue(second.bottom <= after.top)
                doesNotSeeThought(2)
            }
        }

    @Test
    fun `GIVEN a folded run of steps WHEN tapped THEN its steps show in place and tapping again hides them`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A finished answer, its steps folded"))

            onConversation {
                tapsCalendarChecked()

                seesCalendarCheckedTimes(2)
                val thought = boundsOfThought(2)
                val before = boundsOfWords("Let me check your calendar.")
                val after = boundsOfWords("Tomorrow's fairly light. Nothing in the evening.")
                assertTrue(
                    before.bottom <= thought.top && thought.bottom <= after.top,
                    "the steps open where they happened",
                )

                tapsTheFirstCalendarChecked()

                seesCalendarCheckedTimes(1)
                doesNotSeeThought(2)
            }
        }

    @Test
    fun `GIVEN a finished research answer WHEN drawn THEN its fold says what the steps did and what failed`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A researched answer, its steps folded"))

            onConversation {
                // How many steps it holds is still told to a screen reader.
                seesResearchFold(pagesRead = 2, failed = 1, steps = 5)
                doesNotSeeRead("Hong Kong: press freedom index", host = "rsf.org")
            }
        }

    @Test
    fun `GIVEN an answer saved before parts were kept WHEN drawn THEN its text shows as it always did`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A finished exchange"))

            onConversation { seesWords("The panel review is tomorrow at 14:30.") }
        }

    /** The chip went when the tool finished; without the dots the answer looked finished too. */
    @Test
    fun `GIVEN a tool that finished and no new words yet WHEN drawn THEN the dots show under the tool line`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Between a tool and the next words"))

            onConversation {
                val tool = boundsOfCalendarChecked()
                seesThinkingDots()
                val dots = boundsOfTheDots()
                assertTrue(tool.bottom <= dots.top, "the dots sit where the next words will go")
            }
        }

    /** Close under the steps, the dots read as one more step rather than as the turn still going. */
    @Test
    fun `GIVEN a tool that finished and no new words yet WHEN drawn THEN the dots stand at least 16dp clear of the tool line`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Between a tool and the next words"))

            onConversation {
                val tool = boundsOfCalendarChecked()
                val dots = boundsOfTheDots()
                assertTrue(dots.top - tool.bottom >= 16.dp, "gap was ${dots.top - tool.bottom}")
            }
        }

    @Test
    fun `GIVEN the model thinking after its first words WHEN drawn THEN the dots show`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Thinking mid-answer"))

            onConversation { seesThinkingDots() }
        }

    @Test
    fun `GIVEN words arriving WHEN drawn THEN there are no dots`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Answering"))

            onConversation { doesNotSeeThinkingDots() }
        }

    @Test
    fun `GIVEN a tool that could not run WHEN the conversation is shown THEN the trail says the calendar could not be checked`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A tool that couldn't run"))

            onConversation { seesCalendarCouldNotBeChecked() }
        }

    /** A failed turn has a card of its own to show; the dots would say it was still coming. */
    @Test
    fun `GIVEN an answer that failed WHEN the conversation is shown THEN no thinking dots show`() =
        runComposeUiTest {
            conversationScreen(stateNamed("The answer failed"))

            onConversation { doesNotSeeThinkingDots() }
        }

    @Test
    fun `GIVEN every previewed state WHEN it is drawn THEN the agent is shown`() {
        // A chat that couldn't load has no agent to name: its top bar is Back alone. Nor does a new
        // chat that couldn't find one: it says so under the greeting instead.
        provider.values.filter { it.loadFailure == null && it.agentName.isNotEmpty() }.toList().forEach { state ->
            runComposeUiTest {
                conversationScreen(state)

                onConversation { seesAgent("Home Coordinator") }
            }
        }
    }

    // ---- a question that never landed ----------------------------------------

    @Test
    fun `GIVEN a question that never landed WHEN it is shown THEN it carries the error glyph and a retry glyph`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Never reached the hub"))

            onConversation {
                seesTheNotSentGlyph()
                seesTheRetryGlyph()
            }
        }

    @Test
    fun `GIVEN a question that never landed WHEN it is shown THEN Retry sits on the same line after Not sent`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Never reached the hub"))

            onConversation {
                val status = boundsOfNotSent()
                val retry = boundsOfRetryLink()
                val statusMiddle = (status.top + status.bottom) / 2
                val retryMiddle = (retry.top + retry.bottom) / 2
                assertTrue((statusMiddle - retryMiddle).value in -1f..1f, "one line, not stacked")
                assertTrue(retry.left > status.right, "Retry follows the status")
            }
        }

    @Test
    fun `GIVEN a question that never landed WHEN it is shown THEN Retry is still a full touch target`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Never reached the hub"))

            onConversation {
                // A quiet link to look at, but a thumb still needs the whole 48.
                val retry = boundsOfRetryTarget()
                assertTrue(retry.bottom - retry.top >= 48.dp, "was ${retry.bottom - retry.top}")
            }
        }

    // ---- how a waiting status is laid out -------------------------------------

    @Test
    fun `GIVEN a model thinking WHEN the dots show THEN the word sits under them`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Thinking, before the first word"))

            onConversation {
                val dots = boundsOfTheDots()
                val word = boundsOfThinking()
                assertEquals(dots.left, word.left, "the word starts where the dots do")
                assertTrue(word.top > dots.top, "the word is below the dots, not beside them")
            }
        }

    @Test
    fun `GIVEN a dropped stream WHEN it reconnects THEN the detail sits under the label`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Stream dropped, reconnecting"))

            onConversation { assertStacked(label = boundsOfReconnecting(), detail = boundsOfReconnectingDetail()) }
        }

    @Test
    fun `GIVEN a turn past a minute WHEN it is still working THEN the detail sits under the label`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Still working after a minute"))

            onConversation { assertStacked(label = boundsOfStillWorking(), detail = boundsOfStillWorkingDetail()) }
        }

    private fun assertStacked(
        label: DpRect,
        detail: DpRect,
    ) {
        assertEquals(label.left, detail.left, "label and detail share a left edge")
        assertTrue(detail.top >= label.bottom, "the detail is on its own row, under the label")
    }

    // ---- choosing the agent of a new chat ----------------------------------

    @Test
    fun `GIVEN a new chat WHEN the avatar is tapped THEN the sheet offers every agent`() =
        runComposeUiTest {
            conversationScreen(stateNamed("New chat"))

            onConversation {
                tapsTheAvatar()

                seesTheAgentPicker()
                seesAgent("Academic Researcher")
                seesAgent("Hardware Scout")
                seesOwnedBy("Liam")
                // Every card says what its agent may do, in words: all three here can search the web.
                seesAgentsAbleToSearchTheWeb(count = 3)
            }
        }

    @Test
    fun `GIVEN a chat that has started WHEN it is shown THEN there is no way to change its agent`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A finished exchange"))

            onConversation { doesNotSeeAWayToChangeTheAgent() }
        }

    @Test
    fun `GIVEN the sheet is open WHEN another agent is picked THEN it is chosen and the sheet closes`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("New chat"), onAction = { actions += it })

            onConversation {
                tapsTheAvatar()
                picksAgent("Academic Researcher")
            }
            waitForIdle()

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.SelectAgent("agent-research")), actions)
            onConversation { doesNotSeeTheAgentPicker() }
        }

    @Test
    fun `GIVEN the agents did not load WHEN the sheet opens THEN it says so and can ask again`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("New chat, agents didn't load"), onAction = { actions += it })

            onConversation {
                tapsTheAvatar()

                seesAgentsDidNotLoad(keepGoingWith = "Home Coordinator")
                tapsTryAgainInThePicker()
            }
            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.RetryAgents), actions)
        }

    @Test
    fun `GIVEN an agent known and an unreachable hub WHEN the picker opens THEN it names the agent and says the hub can't be reached`() =
        runComposeUiTest {
            conversationScreen(stateNamed("New chat, hub unreachable, an agent known"))

            onConversation {
                tapsTheAvatar()

                seesThePickerSayTheHubCannotBeReachedRightNow(keepGoingWith = "Home Coordinator")
            }
        }

    /** Canvas: New chat · can't reach the hub, no agent yet — app#92. */
    @Test
    fun `GIVEN a new chat with no agent because the hub is unreachable WHEN it is shown THEN it says so with Try again and no blank name`() =
        runComposeUiTest {
            conversationScreen(stateNamed("New chat, hub unreachable, no agent"))

            onConversation {
                seesGreeting("Emma")
                seesTheAgentsCouldNotLoadBecauseTheHubIsUnreachable()
                seesTryAgain()
                seesTheNoAgentPlaceholder()
                seesNoBlankAgentName()
            }
        }

    @Test
    fun `GIVEN a new chat with no agent because the list didn't come WHEN it is shown THEN it says the agents didn't load with Try again`() =
        runComposeUiTest {
            conversationScreen(stateNamed("New chat, agents didn't load, no agent"))

            onConversation {
                seesTheAgentsDidNotLoadUnderTheGreeting()
                seesTryAgain()
                seesNoBlankAgentName()
            }
        }

    @Test
    fun `GIVEN a new chat with no agent WHEN Try again is tapped THEN the agents are asked for`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("New chat, hub unreachable, no agent"), onAction = { actions += it })

            onConversation { tapsTryAgain() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.RetryAgents), actions)
        }

    /** Canvas: Picker · can't reach the hub — app#92. */
    @Test
    fun `GIVEN no agent and an unreachable hub WHEN the picker opens THEN it says the hub can't be reached with Try again`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("New chat, hub unreachable, no agent"), onAction = { actions += it })

            onConversation {
                tapsTheAvatar()

                seesThePickerSayTheHubCannotBeReached()
                doesNotSeeAgent("Home Coordinator")
                tapsTryAgainInThePicker()
            }
            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.RetryAgents), actions)
        }

    /** Canvas: ToolApproveRemove. The removal reads in red and "Remove" is the answer on the right. */
    @Test
    fun `GIVEN a removal waiting on the member WHEN drawn THEN the card says what goes and when and asks Keep it or Remove`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("Approving a removal"), onAction = { decided += it })

            onConversation {
                seesTheRemovalCard()
                seesWords("Print shop")
                seesWords("Fri 11 Sep, 18:00")
                val keep = boundsOfKeep()
                val remove = boundsOfRemove()
                assertTrue(keep.right <= remove.left, "the main action is on the right")

                tapsRemove()
                tapsKeep()
            }

            assertEquals(
                listOf<ChatSessionAction>(
                    ChatSessionAction.Decide("c-1", approved = true),
                    ChatSessionAction.Decide("c-1", approved = false),
                ),
                decided,
            )
        }

    /** Canvas: RepeatAdd. How often sits under the first date, and a new event has no dates to choose between. */
    @Test
    fun `GIVEN a repeating event to add WHEN drawn THEN the card says how often and asks nothing more`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Approving a repeating event"))

            onConversation {
                seesWords("Tue 29 Sep, 07:00")
                seesWords("Every Tue and Thu until 24 Dec")
                doesNotSeeOnlyThisDate()
            }
        }

    /** Canvas: RepeatRemoveA. The switch starts on what the agent understood; Remove sends the member's pick. */
    @Test
    fun `GIVEN one date of a series to remove WHEN the member picks this and following THEN Remove sends that`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Removing one date of a series"),
                onAction = { decided += it },
            )

            onConversation {
                seesWords("Every Tue and Thu until 24 Dec")
                seesOnlyThisDateSelected()
                seesThisAndFollowingNotSelected()
                seesTheNoteForRemovingOnlyThisDate()

                picksThisAndFollowing()
                seesThisAndFollowingSelected()
                seesTheNoteForRemovingThisAndFollowing()
                tapsRemove()
            }

            assertEquals(EventScope.ThisAndFollowing, (decided.editedDecision() as ProposalDetails.CalendarEvent).scope)
        }

    @Test
    fun `GIVEN one date of a series to remove WHEN removed as proposed THEN nothing is sent as edited`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Removing one date of a series"),
                onAction = { decided += it },
            )

            onConversation {
                picksThisAndFollowing()
                picksOnlyThisDate()
                tapsRemove()
            }

            assertNull(decided.editedDecision())
        }

    @Test
    fun `GIVEN one date of a series to change WHEN the member picks this and following and ticks from now on THEN the pick goes with it`() =
        runComposeUiTest {
            val automatic = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Changing one date of a series"),
                onAction = { automatic += it },
            )

            onConversation {
                picksThisAndFollowing()
                ticksAutoApproveChanging()
                tapsApprove()
            }

            assertEquals(
                EventScope.ThisAndFollowing,
                (automatic.editedAutomatic() as ProposalDetails.CalendarEvent).scope,
            )
        }

    @Test
    fun `GIVEN one write approved and one declined WHEN the answer is drawn THEN the fold names both and opens to their record lines`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Approved and declined"))

            onConversation {
                opensTheFoldOfAddedAndDeclined(added = "Dinner together", declined = "Buy flowers")

                seesRecordOfAdding("Dinner together")
                seesRecordOfDeclining("Buy flowers")
            }
        }

    @Test
    fun `GIVEN Send pressed while a card waits WHEN drawn THEN the words stay and the hold line asks for the card first`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Waiting on a card, Send held"))

            onConversation {
                seesHoldLine()
                seesComposerHolding("Also lunch on Sunday?")
                seesWords("Dinner together")
            }
        }

    /** Canvas: ToolFailed. What broke, that nothing was added, and the button that fixes it. */
    @Test
    fun `GIVEN an add the calendar refused WHEN the answer is drawn THEN the card says so and Reconnect calendar opens the connect flow`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("A tool that failed"), onAction = { actions += it })

            onConversation {
                seesTheCalendarRefusedTheAdd()
                seesWhatBrokeAndThatNothingWasAdded()
                // The card says what broke; the red step isn't repeated above it.
                doesNotSeeTheFailedAddAsAStep()

                tapsReconnectCalendar()
            }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.ConnectCalendar), actions)
        }

    /** Canvas: ToolFixedCard. The retry icon asks the answer's question again, as a new message. */
    @Test
    fun `GIVEN a fixed step in the latest answer WHEN the card is drawn THEN it says the calendar is connected and Ask again sends the question`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("A fixed tool, the latest answer"), onAction = { actions += it })

            onConversation {
                seesTheCalendarIsConnected()
                doesNotSeeReconnectCalendar()

                tapsAskAgain()
            }

            assertEquals(
                listOf<ChatSessionAction>(ChatSessionAction.AskAgain("Put the print shop cutoff in my calendar")),
                actions,
            )
        }

    /** Canvas: ToolFixedLater. */
    @Test
    fun `GIVEN a fixed step and a newer message after it WHEN the card is drawn THEN there is no Ask again`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A fixed tool, a newer message after it"))

            onConversation {
                seesTheCalendarIsConnected()
                doesNotSeeAskAgain()
            }
        }

    @Test
    fun `GIVEN an add the calendar refused after other steps WHEN the answer is drawn THEN the red step stays in the fold and the card stays out`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A tool that failed, among other steps"))

            onConversation {
                seesReconnectCalendar()
                opensTheFoldOfTheFailedAdd()

                // Opened, the fold shows the red step under its label; the card is still there.
                seesTheFailedAddTimes(2)
                seesReconnectCalendar()
            }
        }

    // ---- auto-approve from the card (slice 4, PR 5) -------------------------

    /** Canvas: ToolAutoApprove. Ticking the box changes nothing until Approve. */
    @Test
    fun `GIVEN an add waiting on the member WHEN the box is ticked and it is approved THEN it is approved automatically`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Auto-approving an add"),
                onAction = { decided += it },
            )

            onConversation {
                seesAutoApproveAddingOff()

                ticksAutoApproveAdding()
                seesAutoApproveAddingOn()
                tapsApprove()
            }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.ApproveAutomatically("c-1")), decided)
        }

    @Test
    fun `GIVEN an add waiting on the member WHEN approved without ticking THEN it is only approved`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Auto-approving an add"),
                onAction = { decided += it },
            )

            onConversation { tapsApprove() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.Decide("c-1", approved = true)), decided)
        }

    /** Canvas: CalLabelA. With several calendars the card says which one, after the time. */
    @Test
    fun `GIVEN a removal from the work calendar WHEN drawn THEN the card names Work after the time`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Approving a removal from Work"))

            onConversation {
                seesTheRemovalCard()
                seesWords("Fri 11 Sep, 18:00 · Work")
            }
        }

    @Test
    fun `GIVEN a removal waiting on the member WHEN drawn THEN it never offers to make removing automatic`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Approving a removal"))

            onConversation {
                seesTheRemovalCard()
                doesNotSeeAnOfferToMakeRemovingAutomatic()
            }
        }

    /** Canvas: ToolAutoApproved. */
    @Test
    fun `GIVEN an add made automatic WHEN drawn THEN its record says automatic and Undo asks again`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("Adding is automatic"), onAction = { actions += it })

            onConversation {
                seesRecordOfAddingAutomatically("Print shop cutoff")
                seesAddingIsNowAutomatic()
                tapsUndo()
            }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.UndoAutomatic), actions)
        }

    // ---- an event's own notes on its card (app#106, canvas: CardNotes) ------

    @Test
    fun `GIVEN an add with short notes WHEN drawn THEN the card shows them without More`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Approving an add with notes"))

            onConversation {
                seesTheNotesHeading()
                seesWords("We bring the dessert. Marta is allergic to nuts.")
                doesNotSeeMore()
            }
        }

    @Test
    fun `GIVEN an add with long notes WHEN More is tapped THEN the card shows all of them`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Approving an add with long notes"))

            onConversation {
                seesTheNotesCutShort("Panel: Prof. Ferrer")
                tapsMore()

                seesTheNotesWhole("Panel: Prof. Ferrer")
                seesLess()
            }
        }

    @Test
    fun `GIVEN long notes open on a card WHEN Less is tapped THEN the card shows their first lines again`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Approving an add with long notes"))

            onConversation {
                tapsMore()
                tapsLess()

                seesTheNotesCutShort("Panel: Prof. Ferrer")
                seesMore()
            }
        }

    @Test
    fun `GIVEN a change that clears the notes WHEN drawn THEN the card says so`() =
        runComposeUiTest {
            conversationScreen(stateNamed("A change that clears the notes"))

            onConversation {
                seesTheNotesWillBeRemoved()
                doesNotSeeTheNotesHeading()
            }
        }

    @Test
    fun `GIVEN only the dates of a change switched WHEN approved THEN notes ending in a blank line go back as they came`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("Changing one date with notes"), onAction = { decided += it })

            onConversation {
                seesWords("Liam brings the bread. Table for four if Marta comes.")
                picksThisAndFollowing(scrolling = true)
                tapsApprove()
            }

            val sent = decided.editedDecision() as ProposalDetails.CalendarEvent
            assertEquals(EventScope.ThisAndFollowing, sent.scope)
            assertEquals("Liam brings the bread. Table for four if Marta comes.\n\n", sent.notes)
        }

    @Test
    fun `GIVEN a card being edited WHEN the notes are changed THEN they are marked and Approve with changes sends them`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("Approving an add with notes"), onAction = { decided += it })

            onConversation {
                tapsEdit()
                rewritesTheNotes(from = "We bring the dessert. Marta is allergic to nuts.", to = "We bring the cheese.")

                seesTheNotesMarkedChanged()
                tapsApproveWithChanges(scrolling = true)
            }

            val sent = decided.editedDecision() as ProposalDetails.CalendarEvent
            assertEquals("We bring the cheese.", sent.notes)
            assertNull(sent.title)
            assertNull(sent.start)
        }

    // ---- edit before approving (slice 4, PR 4) -------------------------------

    private fun ComposeUiTest.editing(decided: MutableList<ChatSessionAction>) =
        conversationScreen(
            stateNamed("Auto-approving an add"),
            onAction = { decided += it },
        )

    /** What the one card answer sent was changed to: null when it went as proposed. */
    private fun List<ChatSessionAction>.editedDecision(): ProposalDetails? =
        (single() as ChatSessionAction.Decide).edited

    /** The same, for an approval with the from-now-on box ticked. */
    private fun List<ChatSessionAction>.editedAutomatic(): ProposalDetails? =
        (single() as ChatSessionAction.ApproveAutomatically).edited

    private fun sent(start: EventMoment) =
        listOf<ChatSessionAction>(
            ChatSessionAction.Decide(
                toolCallId = "c-1",
                approved = true,
                edited = ProposalDetails.CalendarEvent(title = null, start = start, end = null, allDay = false),
            ),
        )

    /** Canvas: ToolEdit. The title is typed; the day and the time are picked, never typed. */
    @Test
    fun `GIVEN an add waiting on the member WHEN Edit is tapped THEN the title is a field and the day and time open pickers`() =
        runComposeUiTest {
            editing(mutableListOf())

            onConversation {
                val decline = boundsOfDecline()
                val edit = boundsOfEdit()
                val approve = boundsOfApprove()
                assertTrue(decline.right <= edit.left && edit.right <= approve.left, "Decline, Edit, then Approve")

                tapsEdit()

                seesTheTitleField("Dinner together")
                doesNotSeeAFieldHolding("Sat 3 Oct")
                doesNotSeeAFieldHolding("20:00")
                seesTheDay("Sat 3 Oct")
                tapsTheDay()
                seesAPickerOpen()
                dismissesThePicker()
                seesTheTime("20:00")
                tapsTheTime()
                seesAPickerOpen()
            }
        }

    @Test
    fun `GIVEN a card being edited WHEN a time is picked THEN it is marked and Approve with changes sends it`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            editing(decided)

            onConversation {
                tapsEdit()

                tapsTheTime()
                picksHour(21)
                movesOnToMinutes()
                picksMinutes(30)
                confirmsThePicker()

                seesTheTime("21:30")
                seesTheTimeMarkedChanged()
                tapsApproveWithChanges()
            }
            assertEquals(sent(EventMoment(2026, 10, 3, hour = 21, minute = 30)), decided)
        }

    @Test
    fun `GIVEN a card being edited WHEN a day is picked THEN it is marked and Approve with changes sends it`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            editing(decided)

            onConversation {
                tapsEdit()

                tapsTheDay()
                picksDay(weekday = "Sunday", day = 4, month = "October", year = 2026)
                confirmsThePicker()

                seesTheDay("Sun 4 Oct")
                seesTheDayMarkedChanged()
                tapsApproveWithChanges()
            }
            assertEquals(sent(EventMoment(2026, 10, 4, hour = 20, minute = 0)), decided)
        }

    @Test
    fun `GIVEN a picker open WHEN it is dismissed THEN the field stays as proposed`() =
        runComposeUiTest {
            editing(mutableListOf())

            onConversation {
                tapsEdit()

                tapsTheTime()
                picksHour(21)
                dismissesThePicker()

                seesTheTime("20:00")
                doesNotSeeApproveWithChanges()
            }
        }

    @Test
    fun `GIVEN a card being edited WHEN the title is emptied THEN Approve says why and sends nothing`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            editing(decided)

            onConversation {
                tapsEdit()

                retitles(from = "Dinner together", to = "")
                doesNotSeeTheTitleIsMissing()
                tapsApproveWithChanges()

                seesTheTitleIsMissing()
            }
            assertEquals(emptyList(), decided)
        }

    @Test
    fun `GIVEN a card being edited WHEN Cancel is tapped THEN the edits go and plain Approve sends no edit`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            editing(decided)

            onConversation {
                tapsEdit()
                retitles(from = "Dinner together", to = "Dinner out")
                tapsCancel()

                seesWords("Dinner together")
                seesWords("Sat 3 Oct, 20:00")
                tapsApprove()
            }

            assertEquals(
                listOf<ChatSessionAction>(ChatSessionAction.Decide("c-1", approved = true, edited = null)),
                decided,
            )
        }

    @Test
    fun `GIVEN a removal waiting on the member WHEN drawn THEN it offers no Edit`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Approving a removal"))

            onConversation { doesNotSeeEdit() }
        }

    /** Canvas: RepeatChange with Edit. The which-dates pick and the edits go together. */
    @Test
    fun `GIVEN this and following picked on one date of a series WHEN it is edited and approved THEN both the edit and the pick are sent`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Changing one date of a series"),
                onAction = { decided += it },
            )

            onConversation {
                picksThisAndFollowing(scrolling = true)
                tapsEdit(scrolling = true)
                retitles(from = "Gym", to = "Swim")
                tapsApproveWithChanges(scrolling = true)
            }

            val sent = decided.editedDecision() as ProposalDetails.CalendarEvent
            assertEquals("Swim", sent.title)
            assertEquals(EventScope.ThisAndFollowing, sent.scope)
        }

    @Test
    fun `GIVEN one date of a series WHEN only its title is edited THEN it stays a change to that one date`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Changing one date of a series"),
                onAction = { decided += it },
            )

            onConversation {
                tapsEdit(scrolling = true)
                retitles(from = "Gym", to = "Swim")
                tapsApproveWithChanges(scrolling = true)
            }

            val sent = decided.editedDecision() as ProposalDetails.CalendarEvent
            assertEquals("Swim", sent.title)
            assertEquals(EventScope.OnlyThis, sent.scope)
        }

    @Test
    fun `GIVEN one date of a series being edited WHEN drawn THEN the switch is there with the pick and changing it there is what is sent`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Changing one date of a series"),
                onAction = { decided += it },
            )

            onConversation {
                picksThisAndFollowing(scrolling = true)
                tapsEdit(scrolling = true)
                seesThisAndFollowingSelected(scrolling = true)

                picksOnlyThisDate(scrolling = true)
                retitles(from = "Gym", to = "Swim")
                tapsApproveWithChanges(scrolling = true)
            }

            assertEquals(EventScope.OnlyThis, (decided.editedDecision() as ProposalDetails.CalendarEvent).scope)
        }

    // ---- Repeat and Ends in the Edit view (slice 4) ---------------------------

    private fun ComposeUiTest.repeating(decided: MutableList<ChatSessionAction>) =
        conversationScreen(
            stateNamed("Approving a repeating event"),
            onAction = { decided += it },
        )

    private fun repeatSent(decided: List<ChatSessionAction>): RepeatChange? =
        (decided.editedDecision() as ProposalDetails.CalendarEvent).repeatChange

    /** Canvas: RepeatEdit and RepeatEndsPicker. The fields start on the rule as proposed, counted out underneath. */
    @Test
    fun `GIVEN a repeating event to add WHEN Edit is tapped THEN Repeat and Ends show the rule and the caption counts it`() =
        runComposeUiTest {
            repeating(mutableListOf())

            onConversation {
                tapsEdit(scrolling = true)

                seesRepeatWeeklySelected()
                seesWeekdayOn(Weekday.Tuesday)
                seesWeekdayOn(Weekday.Thursday)
                seesWeekdayOff(Weekday.Wednesday)
                seesEndsOnDateSelected()
                seesTheLastDate("Thu 24 Dec")
                seesTheSessionsCounted(sessions = 26, last = "Thu 24 Dec")
                doesNotSeeApproveWithChanges()
            }
        }

    /** Canvas: RepeatEndsAfter. After starts at ten; one more makes eleven, and that is what is sent. */
    @Test
    fun `GIVEN a repeating event being edited WHEN Ends is set to After and stepped up THEN the count is sent`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            repeating(decided)

            onConversation {
                tapsEdit(scrolling = true)

                picksEndsAfter()
                seesTimes(10)
                seesTheLastOneLandingOn("Thu 29 Oct")
                tapsOneMore()
                seesTimes(11)
                tapsApproveWithChanges(scrolling = true)
            }

            val rule = EventRepeat(every = RepeatEvery.Week, weekdays = listOf(1, 3), count = 11)
            assertEquals(RepeatChange.To(rule), repeatSent(decided))
        }

    @Test
    fun `GIVEN a weekly event being edited WHEN a day chip is ticked THEN the days sent include it`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            repeating(decided)

            onConversation {
                tapsEdit(scrolling = true)

                tapsWeekday(Weekday.Wednesday)
                seesWeekdayOn(Weekday.Wednesday)
                tapsApproveWithChanges(scrolling = true)
            }

            val rule =
                EventRepeat(
                    every = RepeatEvery.Week,
                    weekdays = listOf(1, 2, 3),
                    until = EventMoment(2026, 12, 24),
                )
            assertEquals(RepeatChange.To(rule), repeatSent(decided))
        }

    @Test
    fun `GIVEN a weekly event being edited WHEN every day is unticked THEN Approve says why and sends nothing`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            repeating(decided)

            onConversation {
                tapsEdit(scrolling = true)

                tapsWeekday(Weekday.Tuesday)
                tapsWeekday(Weekday.Thursday)
                tapsApproveWithChanges(scrolling = true)

                seesNoDaysAreTicked()
            }
            assertEquals(emptyList(), decided)
        }

    /** A one-off add starts on None; picking Daily makes it repeat, forever until an end is picked. */
    @Test
    fun `GIVEN a one-off add being edited WHEN Daily is picked THEN it is sent as repeating every day`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            editing(decided)

            onConversation {
                tapsEdit(scrolling = true)

                seesRepeatNoneSelected()
                doesNotSeeEndsNever()
                picksRepeatDaily()
                seesEndsNeverSelected()
                tapsApproveWithChanges(scrolling = true)
            }

            val sent = decided.editedDecision() as ProposalDetails.CalendarEvent
            assertEquals(RepeatChange.To(EventRepeat(every = RepeatEvery.Day)), sent.repeatChange)
        }

    /** One date can't have a rule of its own; switching to this and following opens the fields, with no None. */
    @Test
    fun `GIVEN one date of a series being edited WHEN this and following is picked THEN Repeat shows without None`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Changing one date of a series"))

            onConversation {
                tapsEdit(scrolling = true)

                doesNotSeeRepeatWeekly()
                picksThisAndFollowing(scrolling = true)

                seesRepeatWeeklySelected()
                doesNotSeeRepeatNone()
            }
        }

    // ---- remember and forget (slice 5, PR 6) ----------------------------------------------------

    private val vegetarian = "Sam is vegetarian and doesn’t eat fish."

    /** Canvas: MemRemember. Your own memory is replaced, and the card says which one with its age. */
    @Test
    fun `GIVEN a remember over your own memory WHEN drawn THEN it shows what it replaces and offers to stop asking`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Remembering over your own memory"),
                onAction = { decided += it },
            )

            onConversation {
                seesLookedThroughWhatsKnown()
                seesTheRememberCard()
                seesWords("Sam is vegan now.")
                seesItIsForTheHousehold()
                seesItReplaces(vegetarian, meta = "You · Planner · March")
                seesAnOfferToRememberWithoutAsking()
                tapsApprove()
            }

            assertEquals(
                listOf<ChatSessionAction>(ChatSessionAction.Decide("c-1", approved = true, edited = null)),
                decided,
            )
        }

    /** Canvas: MemRememberOther. Liam's stays: the card says so, and that he will be asked. */
    @Test
    fun `GIVEN a remember beside Liams memory WHEN drawn THEN it names him and says his is kept and he is asked`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Remembering beside Liam's memory"))

            onConversation {
                seesWhatTheySaid("Liam", vegetarian, meta = "Planner · March")
                seesTheirsIsKeptAndTheyWillBeAsked("Liam")
                doesNotSeeItReplaces()
            }
        }

    @Test
    fun `GIVEN a remember being edited WHEN Yours is picked THEN Approve with changes sends only whose it is`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Remembering over your own memory"),
                onAction = { decided += it },
            )

            onConversation {
                tapsEdit(scrolling = true)

                seesTheTitleField("Sam is vegan now.")
                seesHouseholdSelected()
                picksYours()
                tapsApproveWithChanges(scrolling = true)
            }

            assertEquals(ProposalDetails.Memory(content = null, household = false), decided.editedDecision())
        }

    /** Kept beside Liam's, it is the household's whatever the switch says, so there is no switch. */
    @Test
    fun `GIVEN a remember beside Liams memory being edited WHEN drawn THEN only the sentence opens`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Remembering beside Liam's memory"))

            onConversation {
                tapsEdit(scrolling = true)

                seesTheTitleField("Sam is vegan now.")
                doesNotSeeWhoseItIs()
            }
        }

    /** Canvas: MemForget. Red, Keep it on the left, Forget on the right; it always asks and has no Edit. */
    @Test
    fun `GIVEN a forget WHEN drawn THEN it shows the memory with whose and when and asks Keep it or Forget`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("Forgetting a memory"), onAction = { decided += it })

            onConversation {
                seesTheForgetCard()
                seesWords("Studio Jury on Friday 17 October, 09:00.")
                seesWords("Yours · Researcher · March")
                doesNotSeeEdit()
                doesNotSeeAnOfferToMakeRemovingAutomatic()
                assertTrue(boundsOfKeep().right <= boundsOfForget().left, "Forget is on the right")

                tapsForget()
                tapsKeep()
            }

            assertEquals(
                listOf<ChatSessionAction>(
                    ChatSessionAction.Decide("c-1", approved = true),
                    ChatSessionAction.Decide("c-1", approved = false),
                ),
                decided,
            )
        }

    /** Canvas: MemForgetHeld. Not stored yet: the card says whose answer it waits on, and Forget takes it back. */
    @Test
    fun `GIVEN a forget of a sentence still waiting on Liam WHEN drawn THEN it says it waits on him and asks Keep it or Forget`() =
        runComposeUiTest {
            val decided = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("Forgetting a sentence still waiting on Liam"),
                onAction = { decided += it },
            )

            onConversation {
                seesTheForgetCard()
                seesWords("The boiler service moved to November this year.")
                seesItWaitsOn("Liam", meta = "Yours · Planner · March")
                tapsForget()
            }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.Decide("c-1", approved = true)), decided)
        }

    // ---- a memory rebuilt from its event (slice 5 wrap-up) -----------------------------------------

    /** The hub sends only the event's title and its start; the card adds the day and time, here in UTC. */
    @Test
    fun `GIVEN a forget of a memory moved in your calendar WHEN drawn THEN it shows the day and time of the event`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Forgetting a memory moved in your calendar"))

            onConversation {
                seesTheForgetCard()
                seesWords("Dinner together on Monday 19 October, 17:30.")
            }
        }

    @Test
    fun `GIVEN a forgotten memory moved in your calendar WHEN drawn THEN its record names the day and time of the event`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Forgot a memory moved in your calendar"))

            onConversation {
                seesWords("Dinner together on Monday 19 October, 17:30.", partly = true)
            }
        }

    @Test
    fun `GIVEN a remember beside Liams event memory WHEN drawn THEN his memory shows the day and time of the event`() =
        runComposeUiTest {
            conversationScreen(stateNamed("Remembering beside Liam's event memory"))

            onConversation {
                seesWhatTheySaid("Liam", "Dinner together on Monday 19 October, 17:30.", meta = "Planner · March")
            }
        }

    // ---- Secret Mode (slice 6, P1) -------------------------------------------

    private val asked =
        ChatMessage(id = "m-1", sessionId = "s-1", role = MessageRole.USER, content = "What's on Saturday?")
    private val answered =
        ChatMessage(id = "m-2", sessionId = "s-1", role = MessageRole.ASSISTANT, content = "Dinner with Liam at eight.")
    private val chat = ConversationSession(id = "s-1", userId = "emma")

    @Test
    fun `GIVEN a chat with messages WHEN Secret Mode is tapped THEN it is asked to turn on`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(
                ChatSessionUiState(session = chat, messages = listOf(asked, answered), agentName = "Home Coordinator"),
                onAction = { actions += it },
            )

            onConversation { turnsSecretModeOn() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.TurnOnSecret), actions)
        }

    @Test
    fun `GIVEN a chat just made secret WHEN drawn THEN the pill reads on with the marker after its messages and the private placeholder`() =
        runComposeUiTest {
            conversationScreen(
                ChatSessionUiState(
                    session = chat.copy(isSecret = true),
                    messages = listOf(asked, answered),
                    agentName = "Home Coordinator",
                    secretParts = listOf(SecretPart(from = 2)),
                ),
            )

            onConversation {
                seesSecretModeOn()
                seesTheSecretMarkerBetween(before = "Dinner with Liam at eight.", after = null)
                seesThePrivatePlaceholder()
            }
        }

    @Test
    fun `GIVEN a chat that turned secret part way WHEN drawn THEN the marker sits where it turned`() =
        runComposeUiTest {
            val secret =
                ChatMessage(
                    id = "m-3",
                    sessionId = "s-1",
                    role = MessageRole.USER,
                    content = "Plan the surprise",
                    isSecret = true,
                )
            conversationScreen(
                ChatSessionUiState(
                    session = chat.copy(isSecret = true),
                    messages = listOf(asked, answered, secret),
                    agentName = "Home Coordinator",
                    secretParts = listOf(SecretPart(from = 2)),
                ),
            )

            onConversation {
                seesTheSecretMarkerBetween(before = "Dinner with Liam at eight.", after = "Plan the surprise")
            }
        }

    @Test
    fun `GIVEN a secret chat WHEN drawn THEN its message box is outlined in dashes`() =
        runComposeUiTest {
            conversationScreen(
                ChatSessionUiState(
                    session = chat.copy(isSecret = true),
                    messages = listOf(asked, answered),
                    agentName = "Home Coordinator",
                    secretParts = listOf(SecretPart(from = 2)),
                ),
            )

            onConversation { seesTheComposerDashed(dashed = true) }
        }

    @Test
    fun `GIVEN an ordinary chat WHEN drawn THEN its message box keeps the solid outline`() =
        runComposeUiTest {
            conversationScreen(
                ChatSessionUiState(session = chat, messages = listOf(asked, answered), agentName = "Home Coordinator"),
            )

            onConversation { seesTheComposerDashed(dashed = false) }
        }

    @Test
    fun `GIVEN a new chat WHEN drawn THEN its Secret Mode pill reads off with no marker`() =
        runComposeUiTest {
            conversationScreen(stateNamed("New chat"))

            onConversation {
                seesSecretModeOff()
                seesNoSecretLine()
            }
        }

    @Test
    fun `GIVEN a new chat WHEN its OFF pill is tapped THEN it is asked to start secret`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(stateNamed("New chat"), onAction = { actions += it })

            onConversation { turnsSecretModeOn() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.TurnOnSecret), actions)
        }

    @Test
    fun `GIVEN a new chat set to start secret WHEN drawn THEN the marker sits under the greeting and the message box is private`() =
        runComposeUiTest {
            conversationScreen(
                stateNamed("New chat").copy(startsSecret = true, secretParts = listOf(SecretPart(from = 0))),
            )

            onConversation {
                seesSecretModeOn()
                seesTheSecretMarkerUnderTheGreeting(memberName = "Emma")
                seesTheComposerDashed(dashed = true)
                seesThePrivatePlaceholder()
            }
        }

    @Test
    fun `GIVEN a new chat set to start secret WHEN its ON pill is tapped THEN it is asked to turn back off`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(
                stateNamed("New chat").copy(startsSecret = true, secretParts = listOf(SecretPart(from = 0))),
                onAction = { actions += it },
            )

            onConversation { turnsSecretModeOff() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.TurnOffSecret), actions)
        }

    // ---- Secret Mode off (slice 6, P2) ---------------------------------------

    private val secretAsk =
        ChatMessage(
            id = "m-3",
            sessionId = "s-1",
            role = MessageRole.USER,
            content = "Plan the surprise",
            isSecret = true,
        )
    private val secretAnswer =
        ChatMessage(
            id = "m-4",
            sessionId = "s-1",
            role = MessageRole.ASSISTANT,
            content = "Can Pere does a set menu.",
            isSecret = true,
        )
    private val afterwards =
        ChatMessage(id = "m-5", sessionId = "s-1", role = MessageRole.USER, content = "Add the plumber on Monday")

    private fun withheld(message: ChatMessage) = message.copy(content = "", withheld = true)

    /** The chat turned secret after [answered] and was turned off again after [secretAnswer]. */
    private fun turnedOff(vararg messages: ChatMessage) =
        ChatSessionUiState(
            session = chat,
            messages = messages.toList(),
            agentName = "Home Coordinator",
            secretParts = listOf(SecretPart(from = 2, until = 4)),
        )

    private val secretNow =
        ChatSessionUiState(
            session = chat.copy(isSecret = true),
            messages = listOf(asked, answered, secretAsk),
            agentName = "Home Coordinator",
            secretParts = listOf(SecretPart(from = 2)),
        )

    @Test
    fun `GIVEN a secret chat WHEN ON is tapped THEN it is asked to turn off`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(secretNow, onAction = { actions += it })

            onConversation { turnsSecretModeOff() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.TurnOffSecret), actions)
        }

    @Test
    fun `GIVEN ON was tapped WHEN the sheet asks THEN it says what turning off does and what stays locked`() =
        runComposeUiTest {
            conversationScreen(secretNow.copy(askingToTurnOffSecret = true))

            onConversation { seesTheTurnOffSheet() }
        }

    @Test
    fun `GIVEN the sheet asking WHEN Keep secret is tapped THEN the chat is kept secret`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(secretNow.copy(askingToTurnOffSecret = true), onAction = { actions += it })

            onConversation { keepsItSecret() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.KeepSecret), actions)
        }

    @Test
    fun `GIVEN the sheet asking WHEN Turn off is tapped THEN it turns off and asks again next time`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(secretNow.copy(askingToTurnOffSecret = true), onAction = { actions += it })

            onConversation { turnsItOff() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.ConfirmSecretOff(dontAskAgain = false)), actions)
        }

    @Test
    fun `GIVEN the sheet asking WHEN Don't ask again is ticked and Turn off tapped THEN it turns off and stops asking`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(secretNow.copy(askingToTurnOffSecret = true), onAction = { actions += it })

            onConversation {
                ticksDontAskAgain()
                turnsItOff()
            }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.ConfirmSecretOff(dontAskAgain = true)), actions)
        }

    @Test
    fun `GIVEN a chat turned off after an open secret part WHEN drawn THEN markers sit where it turned secret and back`() =
        runComposeUiTest {
            conversationScreen(turnedOff(asked, answered, secretAsk, secretAnswer, afterwards))

            onConversation {
                seesSecretFromHereOnBetween(before = "Dinner with Liam at eight.", after = "Plan the surprise")
                seesNoLongerSecretBetween(before = "Can Pere does a set menu.", after = "Add the plumber on Monday")
                seesNoSecretLine()
            }
        }

    @Test
    fun `GIVEN a chat just turned off WHEN drawn THEN the chat is no longer secret from after its last message`() =
        runComposeUiTest {
            conversationScreen(turnedOff(asked, answered, secretAsk, secretAnswer))

            onConversation { seesNoLongerSecretBetween(before = "Can Pere does a set menu.", after = null) }
        }

    @Test
    fun `GIVEN a chat turned off whose secret part the hub withheld WHEN drawn THEN one locked band stands in for it`() =
        runComposeUiTest {
            conversationScreen(turnedOff(asked, answered, withheld(secretAsk), withheld(secretAnswer), afterwards))

            onConversation {
                seesTheLockedSecretPartBetween(messages = 2, before = "Dinner with Liam at eight.", after = null)
                seesNoLongerSecretBetween(before = null, after = "Add the plumber on Monday")
                seesNoSecretFromHereOn()
            }
        }

    @Test
    fun `GIVEN a locked secret part WHEN Unlock is tapped THEN the PIN is asked for`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(
                turnedOff(asked, answered, withheld(secretAsk), withheld(secretAnswer)),
                onAction = { actions += it },
            )

            onConversation { unlocksTheSecretPart() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.Unlock), actions)
        }

    @Test
    fun `GIVEN a chat secret again after an earlier secret part WHEN drawn THEN the earlier part reads from here on and the live one keeps its promise`() =
        runComposeUiTest {
            val secretAgain = secretAsk.copy(id = "m-6", content = "And the cake")
            conversationScreen(
                ChatSessionUiState(
                    session = chat.copy(isSecret = true),
                    messages = listOf(asked, answered, secretAsk, secretAnswer, afterwards, secretAgain),
                    agentName = "Home Coordinator",
                    secretParts = listOf(SecretPart(from = 2, until = 4), SecretPart(from = 5)),
                ),
            )

            onConversation {
                seesSecretFromHereOnBetween(before = "Dinner with Liam at eight.", after = "Plan the surprise")
                seesNoLongerSecretBetween(before = "Can Pere does a set menu.", after = "Add the plumber on Monday")
                seesTheSecretMarkerBetween(before = "Add the plumber on Monday", after = "And the cake")
            }
        }

    @Test
    fun `GIVEN a chat secret from its first message WHEN drawn THEN the marker above it says nothing reaches the household`() =
        runComposeUiTest {
            conversationScreen(
                ChatSessionUiState(
                    session = chat.copy(isSecret = true),
                    messages = listOf(asked.copy(isSecret = true), answered.copy(isSecret = true)),
                    agentName = "Home Coordinator",
                    secretParts = listOf(SecretPart(from = 0)),
                ),
            )

            onConversation { seesTheChatSecretFromItsStart(first = "What's on Saturday?") }
        }

    // ---- the privacy offer (slice 6, P4) -------------------------------------

    private val kept =
        ChatMessage(
            id = "m-3",
            sessionId = "s-1",
            role = MessageRole.USER,
            content = "Don't tell Liam but I want to take him to the cabin",
            isPrivate = true,
        )
    private val safe =
        ChatMessage(
            id = "m-4",
            sessionId = "s-1",
            role = MessageRole.ASSISTANT,
            content = "Your secret's safe with me.",
        )

    private fun offering(offer: SecretOffer?) =
        ChatSessionUiState(
            session = chat,
            messages = listOf(asked, answered, kept, safe),
            agentName = "Home Coordinator",
            secretOffer = offer,
        )

    @Test
    fun `GIVEN a question the hub kept private WHEN drawn THEN the line under it says so in place of its receipt`() =
        runComposeUiTest {
            conversationScreen(offering(offer = null))

            onConversation {
                seesItKeptBetweenUs(question = "Don't tell Liam but I want to take him to the cabin")
                doesNotSeeSent()
            }
        }

    @Test
    fun `GIVEN an ordinary question WHEN drawn THEN nothing says it was kept private`() =
        runComposeUiTest {
            conversationScreen(
                ChatSessionUiState(session = chat, messages = listOf(asked, answered), agentName = "Home Coordinator"),
            )

            onConversation { doesNotSeeItKeptBetweenUs() }
        }

    @Test
    fun `GIVEN the hub judged a question private WHEN drawn THEN the chat offers to go secret`() =
        runComposeUiTest {
            conversationScreen(offering(SecretOffer.Judged))

            onConversation { seesTheSecretOffer(agentNoticed = false) }
        }

    @Test
    fun `GIVEN the agent noticed something private WHEN drawn THEN the offer says it noticed`() =
        runComposeUiTest {
            conversationScreen(offering(SecretOffer.Agent))

            onConversation { seesTheSecretOffer(agentNoticed = true) }
        }

    @Test
    fun `GIVEN no offer WHEN drawn THEN no card offers to go secret`() =
        runComposeUiTest {
            conversationScreen(offering(offer = null))

            onConversation { doesNotSeeTheSecretOffer() }
        }

    @Test
    fun `GIVEN an offer to go secret WHEN the member makes it secret THEN it is asked for`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(offering(SecretOffer.Judged), onAction = { actions += it })

            onConversation { makesItSecret() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.AcceptSecretOffer), actions)
        }

    @Test
    fun `GIVEN an offer to go secret WHEN the member says not now THEN it is declined`() =
        runComposeUiTest {
            val actions = mutableListOf<ChatSessionAction>()
            conversationScreen(offering(SecretOffer.Judged), onAction = { actions += it })

            onConversation { saysNotNow() }

            assertEquals(listOf<ChatSessionAction>(ChatSessionAction.DeclineSecretOffer), actions)
        }

    @Test
    fun `GIVEN the agent offered Secret Mode in its answer WHEN drawn THEN the offer leaves no step behind`() =
        runComposeUiTest {
            val offeredAnswer =
                safe.copy(
                    parts =
                        listOf(
                            AnswerPart.ToolDone(HubTool.OFFER_SECRET_MODE),
                            AnswerPart.Text("Your secret's safe with me."),
                        ),
                )
            conversationScreen(
                offering(SecretOffer.Agent).copy(messages = listOf(asked, answered, kept, offeredAnswer)),
            )

            onConversation {
                seesWords("Your secret's safe with me.")
                seesNoStepForTheOffer()
            }
        }

    @Test
    fun `GIVEN an add refused in Secret Mode WHEN drawn THEN the step says Secret Mode locked it`() =
        runComposeUiTest {
            val refused =
                safe.copy(
                    content = "Nothing was booked.",
                    parts =
                        listOf(
                            AnswerPart.ToolFailed(
                                HubTool.CALENDAR_WRITE,
                                ToolSummary(action = ToolAction.Create, reason = ToolFailureReason.SecretMode),
                            ),
                            AnswerPart.Text("Nothing was booked."),
                        ),
                )
            conversationScreen(
                ChatSessionUiState(
                    session = chat.copy(isSecret = true),
                    messages = listOf(asked, refused),
                    agentName = "Home Coordinator",
                    secretParts = listOf(SecretPart(from = 0)),
                ),
            )

            onConversation { seesItCouldNotAddBecauseSecretModeLocksIt() }
        }

    @Test
    fun `GIVEN an add refused in a private turn of an ordinary chat WHEN drawn THEN the step says it came from a private message`() =
        runComposeUiTest {
            val refused =
                safe.copy(
                    content = "That one stays between us.",
                    parts =
                        listOf(
                            AnswerPart.ToolFailed(
                                HubTool.CALENDAR_WRITE,
                                ToolSummary(action = ToolAction.Create, reason = ToolFailureReason.Private),
                            ),
                            AnswerPart.Text("That one stays between us."),
                        ),
                )
            conversationScreen(
                ChatSessionUiState(
                    session = chat,
                    messages = listOf(kept, refused),
                    agentName = "Home Coordinator",
                ),
            )

            onConversation { seesItCouldNotAddBecauseItCameFromAPrivateMessage() }
        }
}
