package com.homelab.household.presentation.chatsession

import app.cash.turbine.test
import com.homelab.household.domain.exception.ApprovalPendingException
import com.homelab.household.domain.exception.SecretLockedException
import com.homelab.household.domain.exception.ServerOfflineException
import com.homelab.household.domain.model.AgentPersonality
import com.homelab.household.domain.model.AnswerPart
import com.homelab.household.domain.model.ChatMessage
import com.homelab.household.domain.model.ChatStreamEvent
import com.homelab.household.domain.model.ConversationSession
import com.homelab.household.domain.model.EventMoment
import com.homelab.household.domain.model.EventScope
import com.homelab.household.domain.model.EventTime
import com.homelab.household.domain.model.HubTool
import com.homelab.household.domain.model.LookedOverLine
import com.homelab.household.domain.model.MessageRole
import com.homelab.household.domain.model.MessageStatus
import com.homelab.household.domain.model.ProposalDetails
import com.homelab.household.domain.model.ProposalStatus
import com.homelab.household.domain.model.ToolAction
import com.homelab.household.domain.model.ToolApproval
import com.homelab.household.domain.model.ToolFailureReason
import com.homelab.household.domain.model.ToolSource
import com.homelab.household.domain.model.ToolSummary
import com.homelab.household.domain.model.TurnFailureReason
import com.homelab.household.domain.model.User
import com.homelab.household.domain.usecase.AsksBeforeSecretOffUseCase
import com.homelab.household.domain.usecase.CreateSessionUseCase
import com.homelab.household.domain.usecase.DecideToolProposalUseCase
import com.homelab.household.domain.usecase.DeclineSecretOfferUseCase
import com.homelab.household.domain.usecase.GetAgentUseCase
import com.homelab.household.domain.usecase.GetCurrentUserUseCase
import com.homelab.household.domain.usecase.GetSessionUseCase
import com.homelab.household.domain.usecase.ListAgentsUseCase
import com.homelab.household.domain.usecase.ListHouseholdMembersUseCase
import com.homelab.household.domain.usecase.RegenerateAnswerUseCase
import com.homelab.household.domain.usecase.ResumeTurnUseCase
import com.homelab.household.domain.usecase.SetToolApprovalUseCase
import com.homelab.household.domain.usecase.StopAskingBeforeSecretOffUseCase
import com.homelab.household.domain.usecase.StreamChatTurnUseCase
import com.homelab.household.domain.usecase.ToggleSecretModeUseCase
import com.homelab.household.presentation.memories.LocalEventTime
import com.homelab.household.presentation.memories.LocalTime
import com.homelab.household.presentation.memories.MemoryAge
import com.homelab.household.presentation.whenagentsact.WhenAgentsActAction
import com.homelab.household.presentation.whenagentsact.WhenAgentsActViewModel
import dev.mokkery.MockMode
import dev.mokkery.answering.calls
import dev.mokkery.answering.returns
import dev.mokkery.answering.throws
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class ChatSessionViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private val streamChatTurnUseCase = mock<StreamChatTurnUseCase>()
    private val getSessionUseCase = mock<GetSessionUseCase>()
    private val regenerateAnswerUseCase = mock<RegenerateAnswerUseCase>()
    private val resumeTurnUseCase = mock<ResumeTurnUseCase>()
    private val listAgentsUseCase = mock<ListAgentsUseCase>(MockMode.autofill)
    private val createSessionUseCase = mock<CreateSessionUseCase>(MockMode.autofill)
    private val decideToolProposalUseCase = mock<DecideToolProposalUseCase>()
    private val toggleSecretModeUseCase = mock<ToggleSecretModeUseCase>()
    private val declineSecretOfferUseCase = mock<DeclineSecretOfferUseCase>()
    private val getAgentUseCase = mock<GetAgentUseCase>(MockMode.autofill)
    private val getCurrentUserUseCase = mock<GetCurrentUserUseCase>(MockMode.autofill)
    private val listHouseholdMembersUseCase = mock<ListHouseholdMembersUseCase>(MockMode.autofill)
    private val setToolApprovalUseCase = mock<SetToolApprovalUseCase>(MockMode.autofill)
    private val asksBeforeSecretOff = mock<AsksBeforeSecretOffUseCase>()
    private val stopAskingBeforeSecretOff = mock<StopAskingBeforeSecretOffUseCase>(MockMode.autoUnit)

    private lateinit var viewModel: ChatSessionViewModel
    private var memberInputs = 0
    private val secretLocks = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Whether the phone holds an unlock that opens the chat; the hub's 423 tests leave it held. */
    private var phoneOpensChat = true

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel =
            ChatSessionViewModel(
                streamChatTurnUseCase = streamChatTurnUseCase,
                getSessionUseCase = getSessionUseCase,
                listAgentsUseCase = listAgentsUseCase,
                createSessionUseCase = createSessionUseCase,
                regenerateAnswerUseCase = regenerateAnswerUseCase,
                resumeTurnUseCase = resumeTurnUseCase,
                decideToolProposalUseCase = decideToolProposalUseCase,
                toggleSecretModeUseCase = toggleSecretModeUseCase,
                declineSecretOfferUseCase = declineSecretOfferUseCase,
                getAgentUseCase = getAgentUseCase,
                getCurrentUserUseCase = getCurrentUserUseCase,
                listHouseholdMembersUseCase = listHouseholdMembersUseCase,
                setToolApprovalUseCase = setToolApprovalUseCase,
                deviceTimeZone = { ONE_HOUR },
                asksBeforeSecretOff = asksBeforeSecretOff,
                stopAskingBeforeSecretOff = stopAskingBeforeSecretOff,
                onMemberInput = { memberInputs++ },
                secretLocks = secretLocks,
                opensSecretChat = { phoneOpensChat },
            )
    }

    /** The same wiring, with clocks the test sets by hand. */
    private fun viewModelWith(
        timeSource: TimeSource = TimeSource.Monotonic,
        clock: Clock = Clock.System,
    ) = ChatSessionViewModel(
        streamChatTurnUseCase = streamChatTurnUseCase,
        getSessionUseCase = getSessionUseCase,
        listAgentsUseCase = listAgentsUseCase,
        createSessionUseCase = createSessionUseCase,
        regenerateAnswerUseCase = regenerateAnswerUseCase,
        resumeTurnUseCase = resumeTurnUseCase,
        decideToolProposalUseCase = decideToolProposalUseCase,
        toggleSecretModeUseCase = toggleSecretModeUseCase,
        declineSecretOfferUseCase = declineSecretOfferUseCase,
        getAgentUseCase = getAgentUseCase,
        getCurrentUserUseCase = getCurrentUserUseCase,
        listHouseholdMembersUseCase = listHouseholdMembersUseCase,
        setToolApprovalUseCase = setToolApprovalUseCase,
        deviceTimeZone = { ONE_HOUR },
        timeSource = timeSource,
        clock = clock,
    )

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GIVEN a session with two messages WHEN it is loaded THEN the session and both messages show without an error`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1", title = "Chat")
            val messages =
                listOf(
                    ChatMessage(id = "m-1", sessionId = "s-1", role = MessageRole.USER, content = "Hi"),
                    ChatMessage(id = "m-2", sessionId = "s-1", role = MessageRole.ASSISTANT, content = "Hello!"),
                )
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, messages)

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("s-1", state.session?.id)
            assertEquals(2, state.messages.size)
            assertEquals(false, state.isLoading)
            assertNull(state.problem)
        }

    @Test
    fun `GIVEN an opened chat WHEN it is first shown THEN nothing more is fetched`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, emptyList())
            viewModel.open("s-1")
            viewModel.onShown()
            advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(1)) { getSessionUseCase("s-1") }
        }

    @Test
    fun `GIVEN a looked-over chat WHEN it is shown again after answering elsewhere THEN its line is fetched again`() =
        runTest(testDispatcher) {
            val line =
                LookedOverLine(
                    throughMessageId = "m-1",
                    at = kotlin.time.Instant.parse("2026-10-16T10:52:00Z"),
                    remembered = 2,
                    toCheck = 1,
                )
            val messages = listOf(ChatMessage(id = "m-1", sessionId = "s-1", role = MessageRole.USER, content = "Hi"))
            val session = ConversationSession(id = "s-1", userId = "u-1", lookedOver = line)
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, messages)
            viewModel.open("s-1")
            viewModel.onShown()
            advanceUntilIdle()

            val answered = line.copy(toCheck = 0)
            everySuspend { getSessionUseCase("s-1") } returns Pair(session.copy(lookedOver = answered), messages)
            viewModel.onShown()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(answered, state.session?.lookedOver)
            assertEquals(false, state.isLoading)
            assertEquals(messages, state.messages)
        }

    @Test
    fun `GIVEN a chat that was looked over WHEN its sheet closes THEN only the line is fetched again`() =
        runTest(testDispatcher) {
            val line =
                LookedOverLine(
                    throughMessageId = "m-1",
                    at = kotlin.time.Instant.parse("2026-10-16T10:52:00Z"),
                    remembered = 2,
                    toCheck = 1,
                )
            val messages = listOf(ChatMessage(id = "m-1", sessionId = "s-1", role = MessageRole.USER, content = "Hi"))
            val session = ConversationSession(id = "s-1", userId = "u-1", lookedOver = line)
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, messages)
            viewModel.loadSession("s-1")
            advanceUntilIdle()
            assertEquals(line, viewModel.uiState.value.session?.lookedOver)
            assertEquals(LocalTime(hour = 11, minute = 52), viewModel.uiState.value.lookedOverAt)

            val answered = line.copy(
                remembered = 3,
                toCheck = 0,
                at = kotlin.time.Instant.parse("2026-10-16T12:05:00Z"),
            )
            everySuspend { getSessionUseCase("s-1") } returns Pair(session.copy(lookedOver = answered), messages)
            viewModel.onAction(ChatSessionAction.CloseLookedOver)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(answered, state.session?.lookedOver)
            assertEquals(LocalTime(hour = 13, minute = 5), state.lookedOverAt)
            assertEquals(false, state.isLoading)
            assertEquals(1, state.messages.size)
        }

    @Test
    fun `GIVEN a loaded chat WHEN a message is sent and the answer streams in THEN the streaming message clears and the question and the answer are listed`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, emptyList())
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            every { streamChatTurnUseCase("s-1", "How are you?", any()) } returns
                flow {
                    emit(ChatStreamEvent.Delta("I'm "))
                    emit(ChatStreamEvent.Delta("doing great!"))
                    emit(
                        ChatStreamEvent.Done(
                            messageId = "m-done",
                            assistantContent = "I'm doing great!",
                            agentName = "Assistant",
                        ),
                    )
                }

            viewModel.onAction(ChatSessionAction.Send("How are you?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertNull(state.streamingMessage)
            assertEquals(2, state.messages.size) // User message + Assistant completed message
            assertEquals("How are you?", state.messages[0].content)
            assertEquals("I'm doing great!", state.messages[1].content)
        }

    // ---- approval cards (slice 4, PR 3) -----------------------------------

    private val dinner =
        AnswerPart.Proposal(
            toolCallId = "c1",
            tool = "calendar_write",
            action = ToolAction.Create,
            details =
                ProposalDetails.CalendarEvent(
                    title = "Dinner together",
                    start = EventMoment(2026, 10, 3, hour = 20, minute = 30),
                    end = null,
                    allDay = false,
                ),
        )
    private val flowers =
        dinner.copy(
            toolCallId = "c2",
            details = ProposalDetails.CalendarEvent("Buy flowers", null, null, allDay = false),
        )
    private val question =
        ChatMessage(id = "m-1", sessionId = "s-1", role = MessageRole.USER, content = "Dinner Saturday?")

    private fun pausedAnswer(vararg cards: AnswerPart.Proposal) =
        ChatMessage(
            id = "m-2",
            sessionId = "s-1",
            role = MessageRole.ASSISTANT,
            content = "I can add it now.",
            parts = listOf(AnswerPart.Text("I can add it now.")) + cards,
        )

    /** A chat whose newest answer is paused on [cards], opened the way the hub reports it. */
    private fun TestScope.openPaused(vararg cards: AnswerPart.Proposal) {
        val session = ConversationSession(id = "s-1", userId = "u-1", awaitingApproval = true)
        everySuspend { getSessionUseCase("s-1") } returns Pair(session, listOf(question, pausedAnswer(*cards)))
        viewModel.loadSession("s-1")
        advanceUntilIdle()
    }

    @Test
    fun `GIVEN a turn that asks before a write WHEN it pauses THEN the answer stays with its card and the turn waits`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1"), emptyList())
            viewModel.loadSession("s-1")
            advanceUntilIdle()
            every { streamChatTurnUseCase("s-1", "Dinner Saturday?", any()) } returns
                flowOf(
                    ChatStreamEvent.Accepted,
                    ChatStreamEvent.Delta("I can add it now."),
                    ChatStreamEvent.ToolApprovalProposal("c1", "calendar_write", ToolAction.Create, dinner.details),
                    ChatStreamEvent.AwaitingApproval(
                        messageId = "m-2",
                        assistantContent = "I can add it now.",
                        parts = pausedAnswer(dinner).parts,
                    ),
                )

            viewModel.onAction(ChatSessionAction.Send("Dinner Saturday?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.AwaitingApproval, state.turnState)
            assertNull(state.streamingMessage)
            assertEquals(pausedAnswer(dinner).parts, state.messages.last().parts)
            assertEquals(listOf(dinner), state.pendingProposals)
        }

    @Test
    fun `GIVEN a chat opened while a card waits WHEN it loads THEN the turn waits on the card`() =
        runTest(testDispatcher) {
            openPaused(dinner)

            val state = viewModel.uiState.value
            assertEquals(TurnState.AwaitingApproval, state.turnState)
            assertEquals(listOf(dinner), state.pendingProposals)
        }

    @Test
    fun `GIVEN a waiting card WHEN Send is tapped THEN nothing is sent and the text stays and the hold line shows`() =
        runTest(testDispatcher) {
            openPaused(dinner)
            viewModel.onAction(ChatSessionAction.ComposerTextChanged("Also lunch?"))

            viewModel.onAction(ChatSessionAction.Send("Also lunch?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            verify(VerifyMode.not) { streamChatTurnUseCase(any(), any(), any()) }
            assertEquals("Also lunch?", state.composerText)
            assertTrue(state.holdingForCard)
            assertEquals(2, state.messages.size)
        }

    @Test
    fun `GIVEN a waiting card WHEN it is approved THEN the same answer carries on to its end`() =
        runTest(testDispatcher) {
            openPaused(dinner)
            viewModel.onAction(ChatSessionAction.Send("Also lunch?"))
            val done =
                listOf(
                    AnswerPart.Text("I can add it now."),
                    AnswerPart.ToolDone(
                        "calendar_write",
                        ToolSummary(action = ToolAction.Create, title = "Dinner together"),
                    ),
                    AnswerPart.Text("Done."),
                )
            every { decideToolProposalUseCase("s-1", "c1", true, null) } returns
                flowOf(
                    ChatStreamEvent.Accepted,
                    ChatStreamEvent.ToolExecuting("calendar_write", action = ToolAction.Create),
                    ChatStreamEvent.ToolResult(
                        "calendar_write",
                        success = true,
                        summary =
                            done[1].let {
                                (it as AnswerPart.ToolDone).summary
                            },
                    ),
                    ChatStreamEvent.Delta("Done."),
                    ChatStreamEvent.Done(
                        messageId = "m-2",
                        assistantContent = "I can add it now.\n\nDone.",
                        parts = done,
                    ),
                )

            viewModel.onAction(ChatSessionAction.Decide("c1", approved = true))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.Idle, state.turnState)
            assertFalse(state.holdingForCard)
            assertEquals(listOf("m-1", "m-2"), state.messages.map { it.id })
            assertEquals(done, state.messages.last().parts)
            assertTrue(state.pendingProposals.isEmpty())
        }

    @Test
    fun `GIVEN a card being answered WHEN the write runs THEN it takes the card's place in the answer`() =
        runTest(testDispatcher) {
            openPaused(dinner)
            every { decideToolProposalUseCase("s-1", "c1", false, null) } returns
                flow {
                    emit(ChatStreamEvent.Accepted)
                    emit(
                        ChatStreamEvent.ToolDeclined(
                            "calendar_write",
                            ToolSummary(action = ToolAction.Create, title = "Dinner together"),
                        ),
                    )
                    awaitCancellation()
                }

            viewModel.onAction(ChatSessionAction.Decide("c1", approved = false))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.Streaming, state.turnState)
            assertEquals(listOf("m-1"), state.messages.map { it.id })
            assertEquals(
                listOf(
                    AnswerPart.Text("I can add it now."),
                    AnswerPart.Declined(
                        "calendar_write",
                        ToolSummary(action = ToolAction.Create, title = "Dinner together"),
                    ),
                ),
                state.parts,
            )
        }

    @Test
    fun `GIVEN a card approved with changes WHEN it is sent THEN the edit reaches the hub and the card shows it`() =
        runTest(testDispatcher) {
            openPaused(dinner, flowers)
            val later = EventMoment(2026, 10, 3, hour = 21, minute = 0)
            val edit =
                ProposalDetails.CalendarEvent(
                    title = "Dinner at Nonna's",
                    start = later,
                    end = null,
                    allDay = false,
                )
            every { decideToolProposalUseCase("s-1", "c1", true, edit) } returns
                flow {
                    emit(ChatStreamEvent.Accepted)
                    awaitCancellation()
                }

            viewModel.onAction(ChatSessionAction.Decide("c1", approved = true, edited = edit))
            advanceUntilIdle()

            verify { decideToolProposalUseCase("s-1", "c1", true, edit) }
            val card =
                viewModel.uiState.value.parts
                    .filterIsInstance<AnswerPart.Proposal>()
                    .first()
            assertEquals(ProposalStatus.Approved, card.status)
            assertEquals(
                ProposalDetails.CalendarEvent(title = "Dinner at Nonna's", start = later, end = null, allDay = false),
                card.details,
            )
        }

    @Test
    fun `GIVEN two cards WHEN the first is answered THEN the turn still waits on the second`() =
        runTest(testDispatcher) {
            openPaused(dinner, flowers)
            val afterFirst = pausedAnswer(dinner.copy(status = ProposalStatus.Approved), flowers)
            every { decideToolProposalUseCase("s-1", "c1", true, null) } returns
                flowOf(
                    ChatStreamEvent.Accepted,
                    ChatStreamEvent.AwaitingApproval(
                        messageId = "m-2",
                        assistantContent = afterFirst.content,
                        parts = afterFirst.parts,
                    ),
                )

            viewModel.onAction(ChatSessionAction.Decide("c1", approved = true))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.AwaitingApproval, state.turnState)
            assertEquals(listOf(flowers), state.pendingProposals)
            assertEquals(listOf("m-1", "m-2"), state.messages.map { it.id })
        }

    @Test
    fun `GIVEN the hub holding a card this phone has not seen WHEN a message is sent THEN it is held and not failed`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1"), listOf(question))
            viewModel.loadSession("s-1")
            advanceUntilIdle()
            every { streamChatTurnUseCase("s-1", "Also lunch?", any()) } returns
                flow { throw ApprovalPendingException() }
            // Read again, the chat shows the card another phone left waiting.
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(
                    ConversationSession(id = "s-1", userId = "u-1", awaitingApproval = true),
                    listOf(question, pausedAnswer(dinner)),
                )

            viewModel.onAction(ChatSessionAction.Send("Also lunch?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Also lunch?", state.composerText)
            assertTrue(state.holdingForCard)
            assertNull(state.problem)
            assertEquals(TurnState.AwaitingApproval, state.turnState)
            assertEquals(listOf("m-1", "m-2"), state.messages.map { it.id })
        }

    // ---- secret chats locked (slice 6, P1) ----------------------------------

    private val secretQuestion =
        ChatMessage(
            id = "m-9",
            sessionId = "s-1",
            role = MessageRole.USER,
            content = "Plan the surprise",
            isSecret = true,
        )

    private val secretAnswer =
        ChatMessage(
            id = "m-10",
            sessionId = "s-1",
            role = MessageRole.ASSISTANT,
            content = "Can Pere on Saturday.",
            isSecret = true,
        )

    /** A chat secret from its first message, open with the unlock. */
    private fun TestScope.openStartedSecret() {
        everySuspend { getSessionUseCase("s-1") } returns
            Pair(ConversationSession(id = "s-1", userId = "u-1", isSecret = true), listOf(secretQuestion, secretAnswer))
        viewModel.loadSession("s-1")
        advanceUntilIdle()
    }

    @Test
    fun `GIVEN a chat with ordinary messages and then Secret Mode on WHEN secret chats lock THEN the ordinary messages stay and only the secret part folds`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1", isSecret = true), listOf(question, secretQuestion))
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            secretLocks.emit(Unit)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isLocked)
            assertEquals(listOf("Dinner Saturday?", ""), state.messages.map { it.content })
            assertEquals(listOf(false, true), state.messages.map { it.withheld })
        }

    @Test
    fun `GIVEN a chat started secret WHEN secret chats lock THEN every message is withheld and the chat reads as locked`() =
        runTest(testDispatcher) {
            openStartedSecret()

            secretLocks.emit(Unit)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isLocked)
            assertEquals(listOf("m-9", "m-10"), state.messages.map { it.id })
            assertTrue(state.messages.all { it.withheld && it.content.isEmpty() })
        }

    @Test
    fun `GIVEN a chat with Secret Mode on and words in the composer WHEN secret chats lock THEN the composer is empty`() =
        runTest(testDispatcher) {
            openStartedSecret()
            viewModel.onAction(ChatSessionAction.ComposerTextChanged("And the flowers?"))

            secretLocks.emit(Unit)
            advanceUntilIdle()

            assertEquals("", viewModel.uiState.value.composerText)
        }

    @Test
    fun `GIVEN the hub withholding every message of a chat WHEN it is opened THEN the chat reads as locked`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(
                    ConversationSession(id = "s-1", userId = "u-1", isSecret = true),
                    listOf(secretQuestion, secretAnswer).map { it.copy(content = "", withheld = true) },
                )

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isLocked)
            assertNull(state.problem)
        }

    @Test
    fun `GIVEN the hub withholding all but one ordinary message WHEN the chat is opened THEN it does not read as locked`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(
                    ConversationSession(id = "s-1", userId = "u-1", isSecret = true),
                    listOf(question, secretQuestion.copy(content = "", withheld = true)),
                )

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isLocked)
        }

    @Test
    fun `GIVEN an open ordinary chat WHEN secret chats lock THEN it stays as it is`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1"), listOf(question))
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            secretLocks.emit(Unit)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isLocked)
            assertEquals(listOf("m-1"), viewModel.uiState.value.messages.map { it.id })
        }

    @Test
    fun `GIVEN a secret chat still answering WHEN secret chats lock THEN it locks once the answer ends`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1", isSecret = true), listOf(secretQuestion))
            val answer = MutableSharedFlow<ChatStreamEvent>()
            every { streamChatTurnUseCase("s-1", "And the cake?", any()) } returns answer
            viewModel.loadSession("s-1")
            advanceUntilIdle()
            viewModel.onAction(ChatSessionAction.Send("And the cake?"))
            advanceUntilIdle()

            secretLocks.emit(Unit)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isLocked)

            answer.emit(ChatStreamEvent.Done(messageId = "m-11", assistantContent = "Chocolate."))
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isLocked)
        }

    @Test
    fun `GIVEN a locked secret chat WHEN it is unlocked THEN it is read again and shown`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } throws SecretLockedException()
            viewModel.open("s-1")
            advanceUntilIdle()
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1", isSecret = true), listOf(secretQuestion))

            viewModel.unlocked(thenSend = false)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isLocked)
            assertEquals(listOf("m-9"), state.messages.map { it.id })
            assertEquals(listOf(SecretPart(from = 0)), state.secretParts)
        }

    @Test
    fun `GIVEN an ordinary chat WHEN Secret Mode is turned on THEN the chat is secret from after its last message`() =
        runTest(testDispatcher) {
            val ordinary = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(ordinary, listOf(question))
            everySuspend { toggleSecretModeUseCase("s-1", true) } returns ordinary.copy(isSecret = true)
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.TurnOnSecret)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.session?.isSecret == true)
            assertEquals(listOf(SecretPart(from = 1)), state.secretParts)
        }

    @Test
    fun `GIVEN an unreachable hub WHEN Secret Mode is turned on THEN it says Secret Mode didn't change`() =
        runTest(testDispatcher) {
            val ordinary = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(ordinary, listOf(question))
            everySuspend { toggleSecretModeUseCase("s-1", true) } throws ServerOfflineException("offline")
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.TurnOnSecret)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(ChatProblem.ToggleSecret(unreachable = true), state.problem)
            assertFalse(state.isSecret)
        }

    // ---- the privacy offer (slice 6, P4) ---------------------------------------

    private val agentOffered =
        listOf(AnswerPart.ToolDone(HubTool.OFFER_SECRET_MODE), AnswerPart.Text("The 14th it is."))

    /** An ordinary chat whose answer to "Don't tell Liam" has just arrived, as [done] ended it. */
    private fun TestScope.answeredPrivately(done: ChatStreamEvent.Done) {
        loadedSession()
        every { streamChatTurnUseCase("s-1", any(), any()) } returns flowOf(done)
        viewModel.onAction(ChatSessionAction.Send("Don't tell Liam"))
        advanceUntilIdle()
    }

    private val offered =
        ChatStreamEvent.Done(
            messageId = "m-2",
            assistantContent = "Your secret's safe.",
            suggestSecretMode = true,
            isTurnSecret = true,
        )

    @Test
    fun `GIVEN a question the hub judged private WHEN its answer arrives THEN the question reads as private`() =
        runTest(testDispatcher) {
            answeredPrivately(offered)

            assertTrue(viewModel.uiState.value.messages.first { it.role == MessageRole.USER }.isPrivate)
        }

    @Test
    fun `GIVEN a secret chat WHEN an answer arrives THEN its question is not singled out as private`() =
        runTest(testDispatcher) {
            val secret = ConversationSession(id = "s-1", userId = "u-1", isSecret = true)
            everySuspend { getSessionUseCase("s-1") } returns Pair(secret, emptyList())
            viewModel.loadSession("s-1")
            advanceUntilIdle()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns flowOf(offered.copy(suggestSecretMode = false))

            viewModel.onAction(ChatSessionAction.Send("Plan his birthday"))
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.messages.first { it.role == MessageRole.USER }.isPrivate)
        }

    @Test
    fun `GIVEN a question the hub judged private WHEN its answer arrives THEN the chat offers Secret Mode`() =
        runTest(testDispatcher) {
            answeredPrivately(offered)

            assertEquals(SecretOffer.Judged, viewModel.uiState.value.secretOffer)
        }

    @Test
    fun `GIVEN the agent offered Secret Mode WHEN its answer arrives THEN the offer says the agent noticed`() =
        runTest(testDispatcher) {
            answeredPrivately(offered.copy(parts = agentOffered))

            assertEquals(SecretOffer.Agent, viewModel.uiState.value.secretOffer)
        }

    @Test
    fun `GIVEN an ordinary answer WHEN it arrives THEN nothing offers Secret Mode`() =
        runTest(testDispatcher) {
            answeredPrivately(ChatStreamEvent.Done(messageId = "m-2", assistantContent = "Sure."))

            assertNull(viewModel.uiState.value.secretOffer)
        }

    @Test
    fun `GIVEN the agent offering Secret Mode WHEN its step runs THEN no tool is shown running`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(ChatStreamEvent.ToolExecuting(HubTool.OFFER_SECRET_MODE))

            viewModel.onAction(ChatSessionAction.Send("Liam can't find out"))
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.activeTool)
        }

    @Test
    fun `GIVEN an offer of Secret Mode WHEN the member makes it secret THEN the chat is secret from after the answer`() =
        runTest(testDispatcher) {
            answeredPrivately(offered)
            everySuspend { toggleSecretModeUseCase("s-1", true) } returns
                ConversationSession(id = "s-1", userId = "u-1", isSecret = true)

            viewModel.onAction(ChatSessionAction.AcceptSecretOffer)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.session?.isSecret == true)
            assertEquals(listOf(SecretPart(from = 2)), state.secretParts)
            assertNull(state.secretOffer)
        }

    @Test
    fun `GIVEN an offer of Secret Mode WHEN the member says not now THEN the offer goes and the hub is told`() =
        runTest(testDispatcher) {
            answeredPrivately(offered)
            everySuspend { declineSecretOfferUseCase("s-1") } returns Unit

            viewModel.onAction(ChatSessionAction.DeclineSecretOffer)
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.secretOffer)
            verifySuspend(VerifyMode.exactly(1)) { declineSecretOfferUseCase("s-1") }
        }

    @Test
    fun `GIVEN an offer of Secret Mode WHEN the next message is sent THEN the offer goes with it`() =
        runTest(testDispatcher) {
            answeredPrivately(offered)
            every { streamChatTurnUseCase("s-1", any(), any()) } returns flowOf()

            viewModel.onAction(ChatSessionAction.Send("Anyway, what's for dinner?"))
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.secretOffer)
        }

    @Test
    fun `GIVEN a chat that turned secret part way WHEN it is opened THEN the secret part starts at its first secret message`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1", isSecret = true), listOf(question, secretQuestion))

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            assertEquals(listOf(SecretPart(from = 1)), viewModel.uiState.value.secretParts)
        }

    @Test
    fun `GIVEN a secret chat with nothing unlocked WHEN it is opened THEN it reads as locked without an error`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } throws SecretLockedException()

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isLocked)
            assertFalse(state.isLoading)
            assertNull(state.problem)
            assertEquals(emptyList(), state.messages)
        }

    /**
     * A chat with Secret Mode on, open on its ordinary first message, whose next send the hub refuses
     * as locked: the fallback for when the hub has let go an unlock the phone still holds.
     */
    private fun TestScope.openLockedUnderTheMember() {
        everySuspend { getSessionUseCase("s-1") } returns
            Pair(ConversationSession(id = "s-1", userId = "u-1", isSecret = true), listOf(question))
        viewModel.loadSession("s-1")
        advanceUntilIdle()
        every { streamChatTurnUseCase("s-1", "Also lunch?", any()) } returns flow { throw SecretLockedException() }
    }

    /** [openLockedUnderTheMember], with the send already refused. */
    private fun TestScope.refusedAsLocked() {
        openLockedUnderTheMember()
        viewModel.onAction(ChatSessionAction.Send("Also lunch?"))
        advanceUntilIdle()
        every { streamChatTurnUseCase("s-1", "Also lunch?", any()) } returns
            flowOf(ChatStreamEvent.Done(messageId = "m-3", assistantContent = "Soup."))
    }

    @Test
    fun `GIVEN a chat with Secret Mode on that locked while open WHEN a message is sent THEN the words go back to the composer and the PIN pad is asked for`() =
        runTest(testDispatcher) {
            openLockedUnderTheMember()

            viewModel.onAction(ChatSessionAction.Send("Also lunch?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isLocked)
            assertTrue(state.askingForPinToSend)
            assertNull(state.problem)
            assertEquals("Also lunch?", state.composerText)
            assertEquals(TurnState.Idle, state.turnState)
            assertEquals(listOf("m-1"), state.messages.map { it.id })
        }

    @Test
    fun `GIVEN the PIN pad asked for to send WHEN the screen has opened it THEN it is not asked for again`() =
        runTest(testDispatcher) {
            refusedAsLocked()

            viewModel.pinPadAsked()

            assertFalse(viewModel.uiState.value.askingForPinToSend)
        }

    @Test
    fun `GIVEN a send refused as locked WHEN the PIN opens secret chats to send THEN the chat is read again and the message sent once`() =
        runTest(testDispatcher) {
            refusedAsLocked()

            viewModel.unlocked(thenSend = true)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("", state.composerText)
            assertEquals(listOf("Dinner Saturday?", "Also lunch?", "Soup."), state.messages.map { it.content })
            verifySuspend(VerifyMode.exactly(2)) { getSessionUseCase("s-1") }
            verify(VerifyMode.exactly(2)) { streamChatTurnUseCase("s-1", "Also lunch?", any()) }
        }

    @Test
    fun `GIVEN a send refused as locked WHEN the PIN opens secret chats from a band THEN nothing is sent and the words stay`() =
        runTest(testDispatcher) {
            refusedAsLocked()

            viewModel.unlocked(thenSend = false)
            advanceUntilIdle()

            assertEquals("Also lunch?", viewModel.uiState.value.composerText)
            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase("s-1", "Also lunch?", any()) }
        }

    @Test
    fun `GIVEN a send refused as locked WHEN the PIN opens secret chats but the chat cannot be read THEN nothing is sent and the words stay and it says the chat didn't refresh`() =
        runTest(testDispatcher) {
            refusedAsLocked()
            everySuspend { getSessionUseCase("s-1") } throws ServerOfflineException()

            viewModel.unlocked(thenSend = true)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Also lunch?", state.composerText)
            assertEquals(ChatProblem.Reload(unreachable = true), state.problem)
            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase("s-1", "Also lunch?", any()) }
        }

    /** A chat with Secret Mode on, open on its ordinary first message, with no unlock for it on the phone. */
    private fun TestScope.openClosedOnThePhone() {
        phoneOpensChat = false
        everySuspend { getSessionUseCase("s-1") } returns
            Pair(ConversationSession(id = "s-1", userId = "u-1", isSecret = true), listOf(question))
        every { streamChatTurnUseCase("s-1", "Also lunch?", any()) } returns
            flowOf(ChatStreamEvent.Done(messageId = "m-3", assistantContent = "Soup."))
        viewModel.loadSession("s-1")
        advanceUntilIdle()
    }

    @Test
    fun `GIVEN a chat with Secret Mode on and no unlock on the phone WHEN a message is sent THEN the PIN pad is asked for before the hub`() =
        runTest(testDispatcher) {
            openClosedOnThePhone()

            viewModel.onAction(ChatSessionAction.Send("Also lunch?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.askingForPinToSend)
            assertEquals("Also lunch?", state.composerText)
            assertEquals(listOf("m-1"), state.messages.map { it.id })
            verify(VerifyMode.not) { streamChatTurnUseCase(any(), any(), any()) }
        }

    @Test
    fun `GIVEN a send held for the PIN WHEN the PIN opens secret chats to send THEN the chat is read again and the message sent once`() =
        runTest(testDispatcher) {
            openClosedOnThePhone()
            viewModel.onAction(ChatSessionAction.Send("Also lunch?"))
            advanceUntilIdle()
            phoneOpensChat = true

            viewModel.unlocked(thenSend = true)
            advanceUntilIdle()

            val transcript = viewModel.uiState.value.messages.map { it.content }
            assertEquals(listOf("Dinner Saturday?", "Also lunch?", "Soup."), transcript)
            verifySuspend(VerifyMode.exactly(2)) { getSessionUseCase("s-1") }
            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase("s-1", "Also lunch?", any()) }
        }

    @Test
    fun `GIVEN an ordinary chat and no unlock on the phone WHEN a message is sent THEN it goes to the hub`() =
        runTest(testDispatcher) {
            phoneOpensChat = false
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1"), listOf(question))
            every { streamChatTurnUseCase("s-1", "Also lunch?", any()) } returns
                flowOf(ChatStreamEvent.Done(messageId = "m-3", assistantContent = "Soup."))
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.Send("Also lunch?"))
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.askingForPinToSend)
            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase("s-1", "Also lunch?", any()) }
        }

    @Test
    fun `GIVEN an open chat WHEN the member types and sends THEN the secret lock hears both`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1"), listOf(question))
            every { streamChatTurnUseCase("s-1", "Also lunch?", any()) } returns flow { }
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.ComposerTextChanged("Also lunch?"))
            viewModel.onAction(ChatSessionAction.Send("Also lunch?"))
            advanceUntilIdle()

            assertEquals(2, memberInputs)
        }

    // ---- Secret Mode off (slice 6, P2) --------------------------------------

    private val ordinaryAfter =
        ChatMessage(id = "m-12", sessionId = "s-1", role = MessageRole.USER, content = "Add the plumber")

    private val secretChat = ConversationSession(id = "s-1", userId = "u-1", isSecret = true)

    /** A chat that turned secret after [question] and is open on the secret part. */
    private fun TestScope.openSecretChat() {
        everySuspend { getSessionUseCase("s-1") } returns Pair(secretChat, listOf(question, secretQuestion))
        viewModel.loadSession("s-1")
        advanceUntilIdle()
    }

    @Test
    fun `GIVEN a secret chat and a member who is asked first WHEN ON is tapped THEN the sheet asks and nothing turns off yet`() =
        runTest(testDispatcher) {
            openSecretChat()
            everySuspend { asksBeforeSecretOff() } returns true

            viewModel.onAction(ChatSessionAction.TurnOffSecret)
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.askingToTurnOffSecret)
            verifySuspend(VerifyMode.not) { toggleSecretModeUseCase(any(), any()) }
        }

    @Test
    fun `GIVEN a member who ticked Don't ask again WHEN ON is tapped THEN Secret Mode turns off with no sheet`() =
        runTest(testDispatcher) {
            openSecretChat()
            everySuspend { asksBeforeSecretOff() } returns false
            everySuspend { toggleSecretModeUseCase("s-1", false) } returns secretChat.copy(isSecret = false)

            viewModel.onAction(ChatSessionAction.TurnOffSecret)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.askingToTurnOffSecret)
            assertEquals(false, viewModel.uiState.value.session?.isSecret)
        }

    @Test
    fun `GIVEN the sheet asking WHEN Keep secret is tapped THEN it closes and the chat stays secret`() =
        runTest(testDispatcher) {
            openSecretChat()
            everySuspend { asksBeforeSecretOff() } returns true
            viewModel.onAction(ChatSessionAction.TurnOffSecret)
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.KeepSecret)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.askingToTurnOffSecret)
            assertEquals(true, viewModel.uiState.value.session?.isSecret)
            verifySuspend(VerifyMode.not) { toggleSecretModeUseCase(any(), any()) }
        }

    @Test
    fun `GIVEN the sheet asking WHEN Turn off is tapped THEN the hub turns it off and the sheet closes`() =
        runTest(testDispatcher) {
            openSecretChat()
            everySuspend { asksBeforeSecretOff() } returns true
            everySuspend { toggleSecretModeUseCase("s-1", false) } returns secretChat.copy(isSecret = false)
            viewModel.onAction(ChatSessionAction.TurnOffSecret)
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.ConfirmSecretOff(dontAskAgain = false))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.askingToTurnOffSecret)
            assertEquals(false, state.session?.isSecret)
            verifySuspend(VerifyMode.not) { stopAskingBeforeSecretOff() }
        }

    @Test
    fun `GIVEN the sheet asking WHEN Turn off is tapped with Don't ask again ticked THEN the phone stops asking`() =
        runTest(testDispatcher) {
            openSecretChat()
            everySuspend { asksBeforeSecretOff() } returns true
            everySuspend { toggleSecretModeUseCase("s-1", false) } returns secretChat.copy(isSecret = false)
            viewModel.onAction(ChatSessionAction.TurnOffSecret)
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.ConfirmSecretOff(dontAskAgain = true))
            advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(1)) { stopAskingBeforeSecretOff() }
        }

    @Test
    fun `GIVEN a chat that turned secret after its first message WHEN Secret Mode is turned off THEN its secret part ends where it was turned off`() =
        runTest(testDispatcher) {
            openSecretChat()
            everySuspend { toggleSecretModeUseCase("s-1", false) } returns secretChat.copy(isSecret = false)

            viewModel.onAction(ChatSessionAction.ConfirmSecretOff(dontAskAgain = false))
            advanceUntilIdle()

            assertEquals(listOf(SecretPart(from = 1, until = 2)), viewModel.uiState.value.secretParts)
        }

    @Test
    fun `GIVEN a chat made secret with nothing said since WHEN Secret Mode is turned off THEN no secret part is left`() =
        runTest(testDispatcher) {
            val ordinary = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(ordinary, listOf(question))
            everySuspend { toggleSecretModeUseCase("s-1", true) } returns ordinary.copy(isSecret = true)
            everySuspend { toggleSecretModeUseCase("s-1", false) } returns ordinary
            viewModel.loadSession("s-1")
            advanceUntilIdle()
            viewModel.onAction(ChatSessionAction.TurnOnSecret)
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.ConfirmSecretOff(dontAskAgain = false))
            advanceUntilIdle()

            assertEquals(emptyList(), viewModel.uiState.value.secretParts)
        }

    @Test
    fun `GIVEN a chat turned off after a secret stretch WHEN it is opened THEN the secret part runs over the secret messages only`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(secretChat.copy(isSecret = false), listOf(question, secretQuestion, ordinaryAfter))

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            assertEquals(listOf(SecretPart(from = 1, until = 2)), viewModel.uiState.value.secretParts)
        }

    @Test
    fun `GIVEN a chat made secret twice and secret now WHEN it is opened THEN each stretch is a part and the last runs on`() =
        runTest(testDispatcher) {
            val secretAgain = secretQuestion.copy(id = "m-13", content = "And the cake")
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(secretChat, listOf(question, secretQuestion, ordinaryAfter, secretAgain))

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            assertEquals(
                listOf(SecretPart(from = 1, until = 2), SecretPart(from = 3)),
                viewModel.uiState.value.secretParts,
            )
        }

    @Test
    fun `GIVEN a chat turned off right after its secret part WHEN it is opened THEN the part ends at the last message`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(secretChat.copy(isSecret = false), listOf(question, secretQuestion))

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            assertEquals(listOf(SecretPart(from = 1, until = 2)), viewModel.uiState.value.secretParts)
        }

    private val withheldQuestion = secretQuestion.copy(content = "", withheld = true)

    /** A chat turned off after a secret stretch the hub withholds, opened without the unlock. */
    private fun TestScope.openTurnedOffLocked() {
        everySuspend { getSessionUseCase("s-1") } returns
            Pair(secretChat.copy(isSecret = false), listOf(question, withheldQuestion, ordinaryAfter))
        viewModel.open("s-1")
        advanceUntilIdle()
    }

    @Test
    fun `GIVEN a locked secret part WHEN the PIN opens secret chats THEN the chat is read again with the part in place`() =
        runTest(testDispatcher) {
            openTurnedOffLocked()
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(secretChat.copy(isSecret = false), listOf(question, secretQuestion, ordinaryAfter))

            viewModel.unlocked(thenSend = false)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(
                listOf("Dinner Saturday?", "Plan the surprise", "Add the plumber"),
                state.messages.map {
                    it.content
                },
            )
        }

    @Test
    fun `GIVEN a turned off chat with its secret part open WHEN secret chats lock THEN the part folds back and the rest stays`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(secretChat.copy(isSecret = false), listOf(question, secretQuestion, ordinaryAfter))
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            secretLocks.emit(Unit)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isLocked)
            assertEquals(listOf("Dinner Saturday?", "", "Add the plumber"), state.messages.map { it.content })
            assertEquals(listOf(false, true, false), state.messages.map { it.withheld })
        }

    @Test
    fun `GIVEN a chat just turned off with its secret words on screen WHEN secret chats lock THEN those words fold away`() =
        runTest(testDispatcher) {
            val said = question.copy(id = "m-14", content = "Find a restaurant near the cabin")
            everySuspend { getSessionUseCase("s-1") } returns Pair(secretChat, emptyList())
            every { streamChatTurnUseCase("s-1", said.content, any()) } returns
                flowOf(ChatStreamEvent.Done(messageId = "m-15", assistantContent = "Can Pere."))
            everySuspend { toggleSecretModeUseCase("s-1", false) } returns secretChat.copy(isSecret = false)
            viewModel.loadSession("s-1")
            advanceUntilIdle()
            viewModel.onAction(ChatSessionAction.Send(said.content))
            advanceUntilIdle()
            viewModel.onAction(ChatSessionAction.ConfirmSecretOff(dontAskAgain = false))
            advanceUntilIdle()

            secretLocks.emit(Unit)
            advanceUntilIdle()

            assertEquals(listOf("", ""), viewModel.uiState.value.messages.map { it.content })
        }

    // ---- auto-approve from the card (slice 4, PR 5) -------------------------

    private val removal =
        dinner.copy(
            toolCallId = "c3",
            action = ToolAction.Delete,
            details = ProposalDetails.CalendarEvent(title = "Print shop", start = null, end = null, allDay = false),
        )

    /** The rest of an approved turn: the write runs, and the answer ends. */
    private fun approvedTurn(toolCallId: String) {
        every { decideToolProposalUseCase("s-1", toolCallId, true, null) } returns
            flowOf(
                ChatStreamEvent.Accepted,
                ChatStreamEvent.Done(messageId = "m-2", assistantContent = "Done."),
            )
    }

    /** The hub saves the setting. Stubbed, not autofilled: Kotlin/Native can't return a null list. */
    private fun settingsSave() {
        everySuspend { setToolApprovalUseCase(any(), any(), any()) } returns emptyList()
    }

    @Test
    fun `GIVEN the box ticked WHEN the card is approved THEN adding events is made automatic before the turn carries on`() =
        runTest(testDispatcher) {
            openPaused(dinner)
            approvedTurn("c1")
            settingsSave()

            viewModel.onAction(ChatSessionAction.ApproveAutomatically("c1"))
            advanceUntilIdle()

            verifySuspend { setToolApprovalUseCase("calendar_write", ToolAction.Create, true) }
            verify { decideToolProposalUseCase("s-1", "c1", true, null) }
            val state = viewModel.uiState.value
            assertEquals(AutomaticWrite("calendar_write", ToolAction.Create), state.madeAutomatic)
            assertEquals(TurnState.Idle, state.turnState)
        }

    /** The hub's settings, kept the way the hub keeps them: one list, whoever changes it. */
    private class HubSettings {
        var approvals =
            listOf(
                ToolApproval(HubTool.CALENDAR_WRITE, ToolAction.Create, automatic = false),
                ToolApproval(HubTool.CALENDAR_WRITE, ToolAction.Update, automatic = false),
                ToolApproval(HubTool.CALENDAR_WRITE, ToolAction.Delete, automatic = false, alwaysAsks = true),
            )

        fun set(
            tool: String,
            action: ToolAction,
            automatic: Boolean,
        ): List<ToolApproval> {
            approvals =
                approvals.map { if (it.tool == tool && it.action == action) it.copy(automatic = automatic) else it }
            return approvals
        }
    }

    @Test
    fun `GIVEN the card's box ticked WHEN the card is approved THEN the When agents act switch for adding events shows on`() =
        runTest(testDispatcher) {
            val hub = HubSettings()
            everySuspend { setToolApprovalUseCase(any(), any(), any()) } calls
                { (tool: String, action: ToolAction, auto: Boolean) ->
                    hub.set(tool, action, auto)
                }
            openPaused(dinner)
            approvedTurn("c1")

            viewModel.onAction(ChatSessionAction.ApproveAutomatically("c1"))
            advanceUntilIdle()

            val settings = WhenAgentsActViewModel({ hub.approvals }, setToolApprovalUseCase)
            advanceUntilIdle()
            val addEvents = {
                settings.uiState.value.groups
                    .first()
                    .approvals
                    .first { it.action == ToolAction.Create }
            }
            assertTrue(addEvents().automatic)
        }

    @Test
    fun `GIVEN adding events made automatic from the card WHEN the When agents act switch is turned off THEN both show the same setting`() =
        runTest(testDispatcher) {
            val hub = HubSettings()
            everySuspend { setToolApprovalUseCase(any(), any(), any()) } calls
                { (tool: String, action: ToolAction, auto: Boolean) ->
                    hub.set(tool, action, auto)
                }
            openPaused(dinner)
            approvedTurn("c1")
            viewModel.onAction(ChatSessionAction.ApproveAutomatically("c1"))
            advanceUntilIdle()
            val settings = WhenAgentsActViewModel({ hub.approvals }, setToolApprovalUseCase)
            advanceUntilIdle()
            val addEvents = {
                settings.uiState.value.groups
                    .first()
                    .approvals
                    .first { it.action == ToolAction.Create }
            }

            settings.onAction(WhenAgentsActAction.Toggle(HubTool.CALENDAR_WRITE, ToolAction.Create, automatic = false))
            advanceUntilIdle()

            assertFalse(addEvents().automatic)
            assertFalse(hub.approvals.first { it.action == ToolAction.Create }.automatic)
        }

    @Test
    fun `GIVEN a write just made automatic WHEN Undo is tapped THEN it asks again and the line goes`() =
        runTest(testDispatcher) {
            openPaused(dinner)
            approvedTurn("c1")
            settingsSave()
            viewModel.onAction(ChatSessionAction.ApproveAutomatically("c1"))
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.UndoAutomatic)
            advanceUntilIdle()

            verifySuspend { setToolApprovalUseCase("calendar_write", ToolAction.Create, false) }
            assertNull(viewModel.uiState.value.madeAutomatic)
        }

    @Test
    fun `GIVEN an unreachable hub WHEN Undo is tapped on an automatic write THEN it says it couldn't undo`() =
        runTest(testDispatcher) {
            openPaused(dinner)
            approvedTurn("c1")
            settingsSave()
            viewModel.onAction(ChatSessionAction.ApproveAutomatically("c1"))
            advanceUntilIdle()
            everySuspend { setToolApprovalUseCase(any(), any(), any()) } throws ServerOfflineException("offline")

            viewModel.onAction(ChatSessionAction.UndoAutomatic)
            advanceUntilIdle()

            assertEquals(ChatProblem.UndoAutomatic(unreachable = true), viewModel.uiState.value.problem)
        }

    @Test
    fun `GIVEN the setting can't be saved WHEN the ticked card is approved THEN the write is still approved`() =
        runTest(testDispatcher) {
            openPaused(dinner)
            approvedTurn("c1")
            everySuspend { setToolApprovalUseCase(any(), any(), any()) } throws ServerOfflineException("offline")

            viewModel.onAction(ChatSessionAction.ApproveAutomatically("c1"))
            advanceUntilIdle()

            verify { decideToolProposalUseCase("s-1", "c1", true, null) }
            assertNull(viewModel.uiState.value.madeAutomatic)
        }

    @Test
    fun `GIVEN a removal WHEN it is approved automatically THEN nothing is made automatic`() =
        runTest(testDispatcher) {
            openPaused(removal)
            approvedTurn("c3")

            viewModel.onAction(ChatSessionAction.ApproveAutomatically("c3"))
            advanceUntilIdle()

            verifySuspend(VerifyMode.not) { setToolApprovalUseCase(any(), any(), any()) }
            verify { decideToolProposalUseCase("s-1", "c3", true, null) }
            assertNull(viewModel.uiState.value.madeAutomatic)
        }

    @Test
    fun `GIVEN a write made automatic WHEN the next message is sent THEN its Undo line goes with the answer`() =
        runTest(testDispatcher) {
            openPaused(dinner)
            approvedTurn("c1")
            settingsSave()
            viewModel.onAction(ChatSessionAction.ApproveAutomatically("c1"))
            advanceUntilIdle()
            assertNotNull(viewModel.uiState.value.madeAutomatic)
            every { streamChatTurnUseCase("s-1", "Thanks", any()) } returns flow { awaitCancellation() }

            viewModel.onAction(ChatSessionAction.Send("Thanks"))
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.madeAutomatic)
        }

    @Test
    fun `GIVEN an add made automatic WHEN it runs without a card THEN its step says it was automatic`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1"), emptyList())
            viewModel.loadSession("s-1")
            advanceUntilIdle()
            val added = ToolSummary(action = ToolAction.Create, title = "Print shop cutoff")
            every { streamChatTurnUseCase("s-1", "Add the cutoff", any()) } returns
                flow {
                    emit(ChatStreamEvent.Accepted)
                    emit(
                        ChatStreamEvent.ToolResult("calendar_write", success = true, summary = added, automatic = true),
                    )
                    awaitCancellation()
                }

            viewModel.onAction(ChatSessionAction.Send("Add the cutoff"))
            advanceUntilIdle()

            assertEquals(
                listOf(AnswerPart.ToolDone("calendar_write", added, automatic = true)),
                viewModel.uiState.value.parts,
            )
        }

    @Test
    fun `GIVEN an unreachable hub WHEN a chat is opened THEN it says the hub can't be reached and shows no error text`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } throws ServerOfflineException("Server offline")

            viewModel.open("s-1")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(LoadFailure.Unreachable, state.loadFailure)
            assertEquals(false, state.isLoading)
        }

    @Test
    fun `GIVEN a hub that answers with an error WHEN a chat is opened THEN it says the chat couldn't load`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } throws IllegalStateException("boom")

            viewModel.open("s-1")
            advanceUntilIdle()

            assertEquals(LoadFailure.Failed, viewModel.uiState.value.loadFailure)
        }

    @Test
    fun `GIVEN a chat that couldn't load WHEN Try again is tapped THEN it is read again and shows`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } throws ServerOfflineException("Server offline")
            viewModel.open("s-1")
            advanceUntilIdle()
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1"), listOf(question))

            viewModel.onAction(ChatSessionAction.ReloadChat)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertNull(state.loadFailure)
            assertEquals(listOf(question.id), state.messages.map { it.id })
        }

    @Test
    fun `GIVEN a chat that couldn't load WHEN Try again fails again THEN the failure stays`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } throws ServerOfflineException("Server offline")
            viewModel.open("s-1")
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.ReloadChat)
            advanceUntilIdle()

            assertEquals(LoadFailure.Unreachable, viewModel.uiState.value.loadFailure)
        }

    /** A chat that couldn't load, opened, with Try again's read held until [CompletableDeferred.complete]. */
    private fun TestScope.reloadHeld(): CompletableDeferred<Unit> {
        val gate = CompletableDeferred<Unit>()
        var reads = 0
        everySuspend { getSessionUseCase("s-1") } calls {
            reads++
            if (reads > 1) gate.await()
            throw ServerOfflineException("Server offline")
        }
        viewModel.open("s-1")
        advanceUntilIdle()
        viewModel.onAction(ChatSessionAction.ReloadChat)
        runCurrent()
        return gate
    }

    @Test
    fun `GIVEN a chat that couldn't load WHEN Try again is tapped THEN the failure stays while it reads`() =
        runTest(testDispatcher) {
            val gate = reloadHeld()

            assertEquals(LoadFailure.Unreachable, viewModel.uiState.value.loadFailure)
            gate.complete(Unit)
        }

    @Test
    fun `GIVEN Try again already reading WHEN it is tapped again THEN nothing more is read`() =
        runTest(testDispatcher) {
            val gate = reloadHeld()

            viewModel.onAction(ChatSessionAction.ReloadChat)
            runCurrent()

            verifySuspend(VerifyMode.exactly(2)) { getSessionUseCase("s-1") }
            gate.complete(Unit)
        }

    @Test
    fun `GIVEN a chat locked whole WHEN reading it after the PIN can't reach the hub THEN it stays locked and no failure screen shows`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } throws SecretLockedException()
            viewModel.open("s-1")
            advanceUntilIdle()
            everySuspend { getSessionUseCase("s-1") } throws ServerOfflineException("Server offline")

            viewModel.unlocked(thenSend = false)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isLocked)
            assertNull(state.loadFailure)
        }

    @Test
    fun `GIVEN a first message already answered WHEN a second message is sent THEN each question has its own id and is marked sent`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, emptyList())
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow {
                    emit(
                        ChatStreamEvent.Done(
                            messageId = "m-done",
                            assistantContent = "Hi back",
                            agentName = "Assistant",
                        ),
                    )
                }

            // Each turn is let finish: the composer will not take a second message while one
            // is being answered, which is the point of `canSend`.
            viewModel.onAction(ChatSessionAction.Send("First message"))
            advanceUntilIdle()
            viewModel.onAction(ChatSessionAction.Send("Second message"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            val userMessages = state.messages.filter { it.role == MessageRole.USER }
            assertEquals(2, userMessages.size)
            assertTrue(userMessages[0].id != userMessages[1].id, "Message IDs must be unique")
            assertEquals(MessageStatus.SENT, userMessages[0].status)
            assertEquals(MessageStatus.SENT, userMessages[1].status)
        }

    /**
     * The ids only have to be unique, and "unique" cannot mean "the clock happened to tick between
     * two sends". A clock-derived id collides on a platform whose monotonic clock is coarser than
     * the gap between two sends, and fifty in quick succession is how that shows.
     *
     * Each one waits for the last to be answered, because the composer does not take a message
     * while a turn is live — but the turns still land back to back, which is the timing that
     * matters here.
     */
    @Test
    fun `GIVEN a loaded chat WHEN fifty messages are sent one after another THEN every message has its own id`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, emptyList())
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow {
                    emit(
                        ChatStreamEvent.Done(
                            messageId = "m-done",
                            assistantContent = "Hi back",
                            agentName = "Assistant",
                        ),
                    )
                }

            val sends = 50
            repeat(sends) {
                viewModel.onAction(ChatSessionAction.Send("Message $it"))
                advanceUntilIdle()
            }

            val ids =
                viewModel.uiState.value.messages
                    .filter { it.role == MessageRole.USER }
                    .map { it.id }
            assertEquals(sends, ids.size)
            assertEquals(
                sends,
                ids.toSet().size,
                "every send needs its own id; got ${sends - ids.toSet().size} collisions",
            )
        }

    @Test
    fun `GIVEN an offline hub WHEN a message is sent THEN the question is marked failed offline and nothing shows under the composer`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, emptyList())
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            every { streamChatTurnUseCase("s-1", "Offline test", any()) } returns
                flow {
                    throw ServerOfflineException("Network unavailable")
                }

            viewModel.onAction(ChatSessionAction.Send("Offline test"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            val userMessage = state.messages.firstOrNull { it.role == MessageRole.USER }
            assertNotNull(userMessage)
            assertEquals(MessageStatus.FAILED_OFFLINE, userMessage?.status)
            assertNull(state.problem)
        }

    @Test
    fun `GIVEN a hub that fails unexpectedly WHEN a message is sent THEN the question is marked failed with an error and nothing shows under the composer`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, emptyList())
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            every { streamChatTurnUseCase("s-1", "General test", any()) } returns
                flow {
                    throw RuntimeException("Internal error")
                }

            viewModel.onAction(ChatSessionAction.Send("General test"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            val userMessage = state.messages.firstOrNull { it.role == MessageRole.USER }
            assertNotNull(userMessage)
            assertEquals(MessageStatus.FAILED_ERROR, userMessage?.status)
            assertNull(state.problem)
        }

    // ---- which end the turn reached ----------------------------------------

    private fun TestScope.loadedSession(): ConversationSession {
        val session = ConversationSession(id = "s-1", userId = "u-1")
        everySuspend { getSessionUseCase("s-1") } returns Pair(session, emptyList())
        viewModel.loadSession("s-1")
        advanceUntilIdle()
        return session
    }

    @Test
    fun `GIVEN a hub that fails before the first word WHEN a message is sent THEN the question is blamed and the composer is freed`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow { throw ServerOfflineException("Network unavailable") }

            viewModel.onAction(ChatSessionAction.Send("Did this arrive?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(MessageStatus.FAILED_OFFLINE, state.messages.first { it.role == MessageRole.USER }.status)
            assertEquals(TurnState.Idle, state.turnState)
            assertTrue(state.canSend, "nothing was delivered, so sending again is the right move")
        }

    @Test
    fun `GIVEN a stream that drops mid answer WHEN a message is sent THEN the words so far are kept and the answer is blamed`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("Three things, in order of how much "),
                    ChatStreamEvent.Delta("they'll bite."),
                    ChatStreamEvent.Reconnecting,
                )

            viewModel.onAction(ChatSessionAction.Send("What's left before Friday?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Three things, in order of how much they'll bite.", state.streamingMessage)
            assertEquals(TurnState.Reconnecting, state.turnState)
            assertEquals(
                MessageStatus.SENDING,
                state.messages.first { it.role == MessageRole.USER }.status,
                "the question arrived; only the answer is interrupted",
            )
            assertFalse(state.canSend, "a second send would answer 409, so the composer says so instead")
        }

    @Test
    fun `GIVEN a stream that dropped and waited past the active wait WHEN a message is sent THEN the turn is still working rather than failed`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("Three things"),
                    ChatStreamEvent.Reconnecting,
                    ChatStreamEvent.StillWorking,
                )

            viewModel.onAction(ChatSessionAction.Send("What's left before Friday?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.StillWorking, state.turnState)
            assertEquals("Three things", state.streamingMessage)
            assertNull(state.problem, "giving up on waiting is not the answer failing")
            assertFalse(state.canSend)
        }

    @Test
    fun `GIVEN a turn the hub is no longer running WHEN a message is sent THEN the turn is failed and the composer is free`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("Plan"),
                    ChatStreamEvent.Reconnecting,
                    ChatStreamEvent.TurnFailed(),
                )

            viewModel.onAction(ChatSessionAction.Send("Plan meals for the week"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.Failed, state.turnState)
            assertTrue(state.canSend, "the turn is over, so the composer is free again")
        }

    // ---- coming back to a turn --------------------------------------------

    @Test
    fun `GIVEN an answer left still working while the phone was locked WHEN the app comes back THEN it carries on from the last word`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.Accepted,
                    ChatStreamEvent.Delta("Hel"),
                    ChatStreamEvent.Reconnecting,
                    ChatStreamEvent.StillWorking,
                )
            every { resumeTurnUseCase("s-1", any()) } returns
                flowOf(ChatStreamEvent.Reconnecting, ChatStreamEvent.Delta("lo"))
            viewModel.onAction(ChatSessionAction.Send("Say hello"))
            advanceUntilIdle()

            viewModel.onForeground()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Hello", state.streamingMessage)
            assertEquals(TurnState.Streaming, state.turnState)
        }

    @Test
    fun `GIVEN an answer resumed after the phone was locked WHEN it finishes THEN it lands as the answer`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("Hel"),
                    ChatStreamEvent.Reconnecting,
                    ChatStreamEvent.StillWorking,
                )
            every { resumeTurnUseCase("s-1", any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("lo"),
                    ChatStreamEvent.Done(messageId = "m2", assistantContent = "Hello", agentName = "Assistant"),
                )
            viewModel.onAction(ChatSessionAction.Send("Say hello"))
            advanceUntilIdle()

            viewModel.onForeground()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Hello", state.messages.last { it.role == MessageRole.ASSISTANT }.content)
            assertEquals(MessageStatus.SENT, state.messages.first { it.role == MessageRole.USER }.status)
            assertNull(state.streamingMessage)
            assertEquals(TurnState.Idle, state.turnState)
        }

    @Test
    fun `GIVEN a turn still reconnecting in the background WHEN the app comes back THEN it asks right away instead of waiting out the backoff`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow {
                    emit(ChatStreamEvent.Delta("Hel"))
                    emit(ChatStreamEvent.Reconnecting)
                    awaitCancellation()
                }
            every { resumeTurnUseCase("s-1", any()) } returns flowOf(ChatStreamEvent.Delta("lo"))
            viewModel.onAction(ChatSessionAction.Send("Say hello"))
            advanceUntilIdle()

            viewModel.onForeground()
            advanceUntilIdle()

            assertEquals("Hello", viewModel.uiState.value.streamingMessage)
        }

    @Test
    fun `GIVEN nothing being answered WHEN the app comes back THEN nothing is asked of the hub`() =
        runTest(testDispatcher) {
            loadedSession()

            viewModel.onForeground()
            advanceUntilIdle()

            verify(VerifyMode.exactly(0)) { resumeTurnUseCase(any(), any()) }
        }

    // ---- still working while the chat stays open ----------------------------

    @Test
    fun `GIVEN an answer still working WHEN the hub finishes it THEN it shows without leaving the chat`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("Hel"),
                    ChatStreamEvent.StillWorking,
                    ChatStreamEvent.Done(messageId = "m2", assistantContent = "Hello", agentName = "Assistant"),
                )

            viewModel.onAction(ChatSessionAction.Send("Say hello"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Hello", state.messages.last { it.role == MessageRole.ASSISTANT }.content)
            assertEquals(TurnState.Idle, state.turnState)
        }

    @Test
    fun `GIVEN an answer still working WHEN the app goes to the background THEN the phone stops asking`() =
        runTest(testDispatcher) {
            loadedSession()
            var stopped = false
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow {
                    emit(ChatStreamEvent.Delta("Hel"))
                    emit(ChatStreamEvent.StillWorking)
                    try {
                        awaitCancellation()
                    } finally {
                        stopped = true
                    }
                }
            viewModel.onAction(ChatSessionAction.Send("Say hello"))
            advanceUntilIdle()

            viewModel.onBackground()
            advanceUntilIdle()

            assertTrue(stopped, "nothing asks the hub while the app is away")
            assertEquals(TurnState.StillWorking, viewModel.uiState.value.turnState)
        }

    @Test
    fun `GIVEN an answer streaming while the app is in the background WHEN the stream drops THEN the phone stops asking`() =
        runTest(testDispatcher) {
            loadedSession()
            val drops = CompletableDeferred<Unit>()
            var stopped = false
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow {
                    emit(ChatStreamEvent.Delta("Hel"))
                    drops.await()
                    emit(ChatStreamEvent.Reconnecting)
                    try {
                        awaitCancellation()
                    } finally {
                        stopped = true
                    }
                }
            viewModel.onAction(ChatSessionAction.Send("Say hello"))
            advanceUntilIdle()
            viewModel.onBackground()
            advanceUntilIdle()

            drops.complete(Unit)
            advanceUntilIdle()

            assertTrue(stopped, "nothing asks the hub while the app is away")
            assertEquals(TurnState.Reconnecting, viewModel.uiState.value.turnState)
        }

    @Test
    fun `GIVEN an answer streaming WHEN the app goes to the background THEN it keeps streaming`() =
        runTest(testDispatcher) {
            loadedSession()
            var stopped = false
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow {
                    emit(ChatStreamEvent.Delta("Hel"))
                    try {
                        awaitCancellation()
                    } finally {
                        stopped = true
                    }
                }
            viewModel.onAction(ChatSessionAction.Send("Say hello"))
            advanceUntilIdle()

            viewModel.onBackground()
            advanceUntilIdle()

            assertFalse(stopped, "a live stream costs nothing to keep")
            assertEquals(TurnState.Streaming, viewModel.uiState.value.turnState)
        }

    // ---- opening a conversation mid-turn --------------------------------------

    private fun question(id: String = "m1") =
        ChatMessage(
            id = id,
            sessionId = "s-1",
            role = MessageRole.USER,
            content = "Plan the week",
            status = MessageStatus.SENT,
        )

    private fun answer(id: String = "m2") =
        ChatMessage(
            id = id,
            sessionId = "s-1",
            role = MessageRole.ASSISTANT,
            content = "Here's the week",
            status = MessageStatus.SENT,
        )

    @Test
    fun `GIVEN a question still being answered WHEN the conversation is opened THEN the answer streams in`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1", turnRunning = true)
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, listOf(question()))
            every { resumeTurnUseCase("s-1", any()) } returns
                flowOf(ChatStreamEvent.Reconnecting, ChatStreamEvent.Delta("Monday"))

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Monday", state.streamingMessage)
            assertEquals(TurnState.Streaming, state.turnState)
            assertFalse(state.canSend)
        }

    @Test
    fun `GIVEN a question still being answered WHEN the conversation is opened and the answer finishes THEN it lands`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1", turnRunning = true)
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, listOf(question()))
            every { resumeTurnUseCase("s-1", any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("Monday"),
                    ChatStreamEvent.Done(messageId = "m2", assistantContent = "Monday", agentName = "Assistant"),
                )

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Monday", state.messages.last().content)
            assertNull(state.streamingMessage)
            assertEquals(TurnState.Idle, state.turnState)
        }

    @Test
    fun `GIVEN a question whose answer never came WHEN the conversation is opened THEN it offers to try again`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1", turnRunning = false)
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, listOf(question()))

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.Failed, state.turnState)
            assertTrue(state.canSend)
            verify(VerifyMode.exactly(0)) { resumeTurnUseCase(any(), any()) }
        }

    @Test
    fun `GIVEN a conversation that ends in an answer WHEN it is opened THEN nothing is waited for`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, listOf(question(), answer()))

            viewModel.loadSession("s-1")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.Idle, state.turnState)
            assertNull(state.streamingMessage)
            verify(VerifyMode.exactly(0)) { resumeTurnUseCase(any(), any()) }
        }

    // ---- what the agent says that is not the answer ------------------------

    @Test
    fun `GIVEN a hub that has taken the question WHEN a message is sent THEN the question is marked sent at once`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns flowOf(ChatStreamEvent.Accepted)

            viewModel.onAction(ChatSessionAction.Send("What is on tomorrow?"))
            advanceUntilIdle()

            // Not at the end of the answer, which may be a minute away: the receipt says so now.
            assertEquals(
                MessageStatus.SENT,
                viewModel.uiState.value.messages
                    .single()
                    .status,
            )
        }

    @Test
    fun `GIVEN a model that has only reasoned so far WHEN a message is sent THEN the model is marked as thinking and not silent`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(ChatStreamEvent.Reasoning("Okay, the user "), ChatStreamEvent.Reasoning("wants tomorrow."))

            viewModel.onAction(ChatSessionAction.Send("What is on tomorrow?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isThinking)
            assertFalse(state.isSilent, "a model visibly thinking is not a silent hub")
        }

    // ---- the agent waking up: its model loading before the turn can start (homelab#275) ----

    private fun wakingThen(vararg after: ChatStreamEvent) =
        flow {
            emit(ChatStreamEvent.Accepted)
            emit(ChatStreamEvent.ModelLoading)
            after.forEach { emit(it) }
            awaitCancellation()
        }

    private fun TestScope.sendWhileWaking(vararg after: ChatStreamEvent): ChatSessionUiState {
        loadedSession()
        every { streamChatTurnUseCase("s-1", any(), any()) } returns wakingThen(*after)
        viewModel.onAction(ChatSessionAction.Send("What is on this week?"))
        advanceUntilIdle()
        return viewModel.uiState.value
    }

    @Test
    fun `GIVEN the agent's model is not in memory WHEN a message is sent THEN the agent is shown waking up and the hub is not called slow`() =
        runTest(testDispatcher) {
            val state = sendWhileWaking()

            assertTrue(state.isWakingUp)
            assertFalse(state.isSilent, "a model loading is explained, not a silent hub")
        }

    @Test
    fun `GIVEN the agent waking up WHEN it starts to reason THEN it is no longer waking up`() =
        runTest(testDispatcher) {
            assertFalse(sendWhileWaking(ChatStreamEvent.Reasoning("Okay")).isWakingUp)
        }

    @Test
    fun `GIVEN the agent waking up WHEN its first words arrive THEN it is no longer waking up`() =
        runTest(testDispatcher) {
            assertFalse(sendWhileWaking(ChatStreamEvent.Delta("Here")).isWakingUp)
        }

    @Test
    fun `GIVEN the agent waking up WHEN it picks a tool THEN it is no longer waking up`() =
        runTest(testDispatcher) {
            assertFalse(sendWhileWaking(ChatStreamEvent.ToolExecuting("calendar_read")).isWakingUp)
        }

    @Test
    fun `GIVEN the agent waking up WHEN the turn fails THEN it is no longer waking up`() =
        runTest(testDispatcher) {
            assertFalse(sendWhileWaking(ChatStreamEvent.TurnFailed()).isWakingUp)
        }

    @Test
    fun `GIVEN the agent waking up WHEN the answer is done THEN it is no longer waking up`() =
        runTest(testDispatcher) {
            val done = ChatStreamEvent.Done(messageId = "m-2", assistantContent = "Nothing.")

            assertFalse(sendWhileWaking(done).isWakingUp)
        }

    @Test
    fun `GIVEN the agent waking up WHEN the stream breaks THEN it is no longer waking up`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow {
                    emit(ChatStreamEvent.ModelLoading)
                    throw RuntimeException("Connection reset")
                }

            viewModel.onAction(ChatSessionAction.Send("What is on this week?"))
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isWakingUp)
        }

    @Test
    fun `GIVEN the model went cold while a card waited WHEN the card is approved and the write is done THEN the agent is shown waking up`() =
        runTest(testDispatcher) {
            openPaused(dinner)
            val added = ToolSummary(action = ToolAction.Create, title = "Dinner together")
            every { decideToolProposalUseCase("s-1", "c1", true, null) } returns
                flow {
                    emit(ChatStreamEvent.Accepted)
                    emit(ChatStreamEvent.ToolExecuting("calendar_write"))
                    emit(ChatStreamEvent.ToolResult("calendar_write", success = true, summary = added))
                    emit(ChatStreamEvent.ModelLoading)
                    awaitCancellation()
                }

            viewModel.onAction(ChatSessionAction.Decide("c1", approved = true))
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isWakingUp)
        }

    @Test
    fun `GIVEN a tool that is running WHEN a message is sent THEN the tool is shown while it runs`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(ChatStreamEvent.ToolExecuting("calendar_read"))

            viewModel.onAction(ChatSessionAction.Send("What is on tomorrow?"))
            advanceUntilIdle()

            assertEquals("calendar_read", viewModel.uiState.value.activeTool)
        }

    @Test
    fun `GIVEN a write running WHEN shown THEN its action is shown with it and goes when it is done`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(ChatStreamEvent.ToolExecuting("calendar_write", action = ToolAction.Delete))

            viewModel.onAction(ChatSessionAction.Send("Cancel the print shop thing"))
            advanceUntilIdle()

            assertEquals("calendar_write", viewModel.uiState.value.activeTool)
            assertEquals(ToolAction.Delete, viewModel.uiState.value.activeToolAction)
        }

    @Test
    fun `GIVEN a write that finished WHEN the next tool runs THEN no action is left over from it`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.ToolExecuting("calendar_write", action = ToolAction.Delete),
                    ChatStreamEvent.ToolResult("calendar_write", success = true),
                    ChatStreamEvent.ToolExecuting("calendar_read"),
                )

            viewModel.onAction(ChatSessionAction.Send("Cancel it and tell me what's left"))
            advanceUntilIdle()

            assertEquals("calendar_read", viewModel.uiState.value.activeTool)
            assertNull(viewModel.uiState.value.activeToolAction)
        }

    @Test
    fun `GIVEN a tool that finishes and one that fails WHEN they run THEN each leaves its part and the failure says so`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.ToolExecuting("calendar_read"),
                    ChatStreamEvent.ToolResult("calendar_read", success = true),
                    ChatStreamEvent.ToolExecuting("searxng_search"),
                    ChatStreamEvent.ToolResult("searxng_search", success = false, error = "offline"),
                )

            viewModel.onAction(ChatSessionAction.Send("What is on tomorrow?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertNull(state.activeTool)
            assertEquals(
                listOf(AnswerPart.ToolDone("calendar_read"), AnswerPart.ToolFailed("searxng_search")),
                state.parts,
            )
        }

    /** The live line shows the query, the results and why a step failed, as the reopened chat will (#40). */
    @Test
    fun `GIVEN tool results with summaries WHEN they arrive THEN each part carries its summary`() =
        runTest(testDispatcher) {
            loadedSession()
            val menu = ToolSource("Menu", "https://lapubilla.cat/")
            val found = ToolSummary(query = "dinner", count = 1, sources = listOf(menu))
            val scmp = ToolSource("", "https://scmp.com/")
            val blocked = ToolSummary(reason = ToolFailureReason.Blocked, sources = listOf(scmp))
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.ToolExecuting("searxng_search"),
                    ChatStreamEvent.ToolResult("searxng_search", success = true, summary = found),
                    ChatStreamEvent.ToolExecuting("read_page"),
                    ChatStreamEvent.ToolResult("read_page", success = false, summary = blocked),
                )

            viewModel.onAction(ChatSessionAction.Send("Dinner near Gràcia?"))
            advanceUntilIdle()

            assertEquals(
                listOf(AnswerPart.ToolDone("searxng_search", found), AnswerPart.ToolFailed("read_page", blocked)),
                viewModel.uiState.value.parts,
            )
        }

    /** Issue #33: the tool used to be drawn above the whole answer, and the two stretches ran together. */
    @Test
    fun `GIVEN text then a tool then more text WHEN it streams THEN the parts keep that order`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("Let me "),
                    ChatStreamEvent.Delta("check."),
                    ChatStreamEvent.ToolExecuting("web_search"),
                    ChatStreamEvent.ToolResult("web_search", success = true),
                    ChatStreamEvent.Delta("It stays "),
                    ChatStreamEvent.Delta("dry."),
                )

            viewModel.onAction(ChatSessionAction.Send("Will Saturday stay dry?"))
            advanceUntilIdle()

            assertEquals(
                listOf(
                    AnswerPart.Text("Let me check."),
                    AnswerPart.ToolDone("web_search"),
                    AnswerPart.Text("It stays dry."),
                ),
                viewModel.uiState.value.parts,
            )
        }

    /** Backend #5: words that said something was done that no tool did are taken back, and the new answer follows. */
    @Test
    fun `GIVEN the hub takes back words that claimed too much WHEN the new answer streams THEN only the new words follow the earlier steps`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("Let me look. "),
                    ChatStreamEvent.ToolExecuting("calendar_read"),
                    ChatStreamEvent.ToolResult("calendar_read", success = true),
                    ChatStreamEvent.Delta("Done, it is in."),
                    ChatStreamEvent.Retract(
                        listOf(AnswerPart.Text("Let me look. "), AnswerPart.ToolDone("calendar_read")),
                    ),
                    ChatStreamEvent.Delta("Saturday is free; shall I add it?"),
                )

            viewModel.onAction(ChatSessionAction.Send("Put the jeweller in on Saturday"))
            advanceUntilIdle()

            assertEquals(
                listOf(
                    AnswerPart.Text("Let me look. "),
                    AnswerPart.ToolDone("calendar_read"),
                    AnswerPart.Text("Saturday is free; shall I add it?"),
                ),
                viewModel.uiState.value.parts,
            )
        }

    @Test
    fun `GIVEN the hub takes back words that claimed too much WHEN the new answer streams THEN the streamed text drops them too`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("Done, it is in."),
                    ChatStreamEvent.Retract(emptyList()),
                    ChatStreamEvent.Delta("Shall I add it?"),
                )

            viewModel.onAction(ChatSessionAction.Send("Put the jeweller in on Saturday"))
            advanceUntilIdle()

            assertEquals("Shall I add it?", viewModel.uiState.value.streamingMessage)
        }

    /** Timed from the first thought of each stretch to whatever ends it: a tool, a word, the end. */
    @Test
    fun `GIVEN thinking before each stretch WHEN it streams THEN each stretch has its own thought where it happened`() =
        runTest(testDispatcher) {
            val clock = TestTimeSource()
            viewModel = viewModelWith(clock)
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow {
                    emit(ChatStreamEvent.Reasoning("I need the calendar."))
                    clock += 3.seconds
                    emit(ChatStreamEvent.ToolExecuting("calendar_read"))
                    clock += 20.seconds // the tool running is not thinking
                    emit(ChatStreamEvent.ToolResult("calendar_read", success = true))
                    emit(ChatStreamEvent.Reasoning("Two events."))
                    clock += 1.seconds
                    emit(ChatStreamEvent.Delta("Two things."))
                }

            viewModel.onAction(ChatSessionAction.Send("What is on tomorrow?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(
                listOf(
                    AnswerPart.Thought(3),
                    AnswerPart.ToolDone("calendar_read"),
                    AnswerPart.Thought(1),
                    AnswerPart.Text("Two things."),
                ),
                state.parts,
            )
            assertFalse(state.isThinking, "once the answer begins, the thinking steps aside")
        }

    /** The chip goes when the tool is done; something has to say the answer is still coming. */
    @Test
    fun `GIVEN a tool that finished after the first words WHEN the next words have not come THEN the turn is waiting for them`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow {
                    emit(ChatStreamEvent.Delta("Let me check."))
                    emit(ChatStreamEvent.ToolExecuting("web_search"))
                    emit(ChatStreamEvent.ToolResult("web_search", success = true))
                    awaitCancellation()
                }

            viewModel.onAction(ChatSessionAction.Send("Will Saturday stay dry?"))
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isWaitingForWords)
        }

    @Test
    fun `GIVEN a turn waiting after a tool WHEN the next words arrive THEN it is no longer waiting`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flow {
                    emit(ChatStreamEvent.Delta("Let me check."))
                    emit(ChatStreamEvent.ToolExecuting("web_search"))
                    emit(ChatStreamEvent.ToolResult("web_search", success = true))
                    emit(ChatStreamEvent.Delta("It stays dry."))
                    awaitCancellation()
                }

            viewModel.onAction(ChatSessionAction.Send("Will Saturday stay dry?"))
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isWaitingForWords)
        }

    @Test
    fun `GIVEN a finished answer WHEN the hub sends no parts THEN the message keeps the parts it streamed`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.ToolExecuting("calendar_read"),
                    ChatStreamEvent.ToolResult("calendar_read", success = true),
                    ChatStreamEvent.Delta("A light day."),
                    ChatStreamEvent.Done(messageId = "m-2", assistantContent = "A light day."),
                )

            viewModel.onAction(ChatSessionAction.Send("What is on tomorrow?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(
                listOf(AnswerPart.ToolDone("calendar_read"), AnswerPart.Text("A light day.")),
                state.messages.single { it.id == "m-2" }.parts,
            )
            assertTrue(state.parts.isEmpty())
            assertNull(state.activeTool)
        }

    @Test
    fun `GIVEN a finished answer WHEN the hub sends its parts THEN the message keeps the hub's`() =
        runTest(testDispatcher) {
            loadedSession()
            val saved =
                listOf(AnswerPart.Thought(2), AnswerPart.ToolDone("calendar_read"), AnswerPart.Text("A light day."))
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.ToolExecuting("calendar_read"),
                    ChatStreamEvent.ToolResult("calendar_read", success = true),
                    ChatStreamEvent.Delta("A light day."),
                    ChatStreamEvent.Done(messageId = "m-2", assistantContent = "A light day.", parts = saved),
                )

            viewModel.onAction(ChatSessionAction.Send("What is on tomorrow?"))
            advanceUntilIdle()

            assertEquals(
                saved,
                viewModel.uiState.value.messages
                    .single { it.id == "m-2" }
                    .parts,
            )
        }

    @Test
    fun `GIVEN an answer resumed after a lock WHEN more text and a tool arrive THEN they carry on after the parts already shown`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(
                    ChatStreamEvent.Accepted,
                    ChatStreamEvent.Delta("Let me "),
                    ChatStreamEvent.Reconnecting,
                    ChatStreamEvent.StillWorking,
                )
            every { resumeTurnUseCase("s-1", any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("check."),
                    ChatStreamEvent.ToolExecuting("web_search"),
                    ChatStreamEvent.ToolResult("web_search", success = true),
                    ChatStreamEvent.Delta("Dry."),
                )
            viewModel.onAction(ChatSessionAction.Send("Will Saturday stay dry?"))
            advanceUntilIdle()

            viewModel.onForeground()
            advanceUntilIdle()

            assertEquals(
                listOf(AnswerPart.Text("Let me check."), AnswerPart.ToolDone("web_search"), AnswerPart.Text("Dry.")),
                viewModel.uiState.value.parts,
            )
        }

    @Test
    fun `GIVEN a failed first turn WHEN a second message is sent THEN nothing is left over from the last turn`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", "First", any()) } returns
                flowOf(
                    ChatStreamEvent.Reasoning("Hmm."),
                    ChatStreamEvent.ToolExecuting("calendar_read"),
                    ChatStreamEvent.ToolResult("calendar_read", success = false),
                    ChatStreamEvent.TurnFailed(),
                )
            every { streamChatTurnUseCase("s-1", "Second", any()) } returns flowOf(ChatStreamEvent.Accepted)
            viewModel.onAction(ChatSessionAction.Send("First"))
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.Send("Second"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isThinking)
            assertTrue(state.parts.isEmpty())
            assertTrue(state.isSilent, "a turn that has heard nothing yet is silent")
        }

    /**
     * The turn that answered nothing at all, and then would not let go.
     *
     * A stream that finished without saying how left the composer believing a turn was still
     * running, so it refused every later message — silently, since a send it will not take clears
     * nothing and says nothing. Two messages typed, neither sent, and an empty bubble on screen.
     */
    @Test
    fun `GIVEN a turn that ends without a word WHEN a message is sent THEN the turn is failed and the composer is free`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns flowOf(ChatStreamEvent.TurnFailed())

            viewModel.onAction(ChatSessionAction.Send("What's left before Friday?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.Failed, state.turnState)
            assertTrue(state.canSend, "a turn that is over must not go on blocking the composer")
        }

    @Test
    fun `GIVEN an agent that cannot be reached WHEN a message is sent THEN the turn is failed for that reason`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(ChatStreamEvent.TurnFailed(TurnFailureReason.AgentUnavailable))

            viewModel.onAction(ChatSessionAction.Send("What's left before Friday?"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.Failed, state.turnState)
            assertEquals(TurnFailureReason.AgentUnavailable, state.failureReason)
        }

    @Test
    fun `GIVEN a turn that failed because the agent could not be reached WHEN trying again THEN the reason is gone`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(ChatStreamEvent.TurnFailed(TurnFailureReason.AgentUnavailable))
            viewModel.onAction(ChatSessionAction.Send("What's left before Friday?"))
            advanceUntilIdle()
            every { regenerateAnswerUseCase("s-1", any()) } returns flowOf(ChatStreamEvent.Delta("Two things"))

            viewModel.onAction(ChatSessionAction.TryAgain)
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.failureReason)
        }

    @Test
    fun `GIVEN a failed answer WHEN Try again can't reach the hub THEN the answer still shows as failed with its reason`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(ChatStreamEvent.TurnFailed(TurnFailureReason.AgentUnavailable))
            viewModel.onAction(ChatSessionAction.Send("What's left before Friday?"))
            advanceUntilIdle()
            every { regenerateAnswerUseCase("s-1", any()) } returns
                flow { throw ServerOfflineException("Network unavailable") }

            viewModel.onAction(ChatSessionAction.TryAgain)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.Failed, state.turnState)
            assertEquals(TurnFailureReason.AgentUnavailable, state.failureReason)
            assertEquals(ChatProblem.RetryAnswer(unreachable = true), state.problem)
        }

    @Test
    fun `GIVEN a failed turn that has ended WHEN a second message is sent THEN both questions are in the chat`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns flowOf(ChatStreamEvent.TurnFailed())
            viewModel.onAction(ChatSessionAction.Send("The first one"))
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.Send("And the second"))
            advanceUntilIdle()

            val asked =
                viewModel.uiState.value.messages
                    .filter { it.role == MessageRole.USER }
                    .map { it.content }
            assertEquals(listOf("The first one", "And the second"), asked)
        }

    @Test
    fun `GIVEN an answer already on screen WHEN a message is sent THEN the recovery is told which answer is on screen`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(
                    session,
                    listOf(
                        ChatMessage(id = "m-1", sessionId = "s-1", role = MessageRole.USER, content = "Last week"),
                        ChatMessage(id = "m-2", sessionId = "s-1", role = MessageRole.ASSISTANT, content = "An answer"),
                    ),
                )
            viewModel.loadSession("s-1")
            advanceUntilIdle()

            every { streamChatTurnUseCase("s-1", any(), "m-2") } returns flowOf(ChatStreamEvent.Delta("New"))

            viewModel.onAction(ChatSessionAction.Send("And this week?"))
            advanceUntilIdle()

            // Without "m-2" the stubbing would not match and nothing would stream.
            assertEquals("New", viewModel.uiState.value.streamingMessage)
        }

    @Test
    fun `GIVEN a failed turn WHEN trying again THEN a fresh answer arrives without a second copy of the question`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(ChatStreamEvent.Delta("Plan"), ChatStreamEvent.TurnFailed())
            viewModel.onAction(ChatSessionAction.Send("Plan meals for the week"))
            advanceUntilIdle()

            every { regenerateAnswerUseCase("s-1", any()) } returns
                flowOf(
                    ChatStreamEvent.Delta("Here is the week."),
                    ChatStreamEvent.Done(messageId = "m-9", assistantContent = "Here is the week."),
                )

            viewModel.onAction(ChatSessionAction.TryAgain)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(TurnState.Idle, state.turnState)
            assertEquals(
                1,
                state.messages.count { it.role == MessageRole.USER },
                "regenerating must not add a second copy of the question",
            )
            assertEquals("Here is the week.", state.messages.last { it.role == MessageRole.ASSISTANT }.content)
        }

    // ---- what happens to what you typed ------------------------------------

    @Test
    fun `GIVEN a typed message WHEN it is sent THEN it leaves the composer`() =
        runTest(testDispatcher) {
            loadedSession()
            every { streamChatTurnUseCase("s-1", any(), any()) } returns
                flowOf(ChatStreamEvent.Done(messageId = "m-1", assistantContent = "Hello back"))

            viewModel.onAction(ChatSessionAction.ComposerTextChanged("Hi"))
            viewModel.onAction(ChatSessionAction.Send("Hi"))
            advanceUntilIdle()

            assertEquals("", viewModel.uiState.value.composerText)
        }

    @Test
    fun `GIVEN a new chat where the hub refuses to create one WHEN a typed message is sent THEN the text stays in the composer and it says the chat didn't start`() =
        runTest(testDispatcher) {
            // A brand new chat, and the hub refuses to create one. Nothing typed is ever cleared
            // (design notes §2): losing the message is worse than the failure that caused it.
            everySuspend { listAgentsUseCase() } returns emptyList()

            viewModel.open(null)
            advanceUntilIdle()
            viewModel.onAction(ChatSessionAction.ComposerTextChanged("Hi"))
            viewModel.onAction(ChatSessionAction.Send("Hi"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Hi", state.composerText)
            assertEquals(ChatProblem.StartChat(unreachable = false), state.problem)
        }

    @Test
    fun `GIVEN an unreachable hub WHEN the first message of a new chat is sent THEN it says the chat didn't start and keeps the text`() =
        runTest(testDispatcher) {
            everySuspend { listAgentsUseCase() } returns listOf(coordinator)
            everySuspend { createSessionUseCase(any(), any(), any()) } throws ServerOfflineException("hub down")
            viewModel.open(null)
            advanceUntilIdle()
            viewModel.onAction(ChatSessionAction.ComposerTextChanged("Hi"))

            viewModel.onAction(ChatSessionAction.Send("Hi"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Hi", state.composerText)
            assertEquals(ChatProblem.StartChat(unreachable = true), state.problem)
        }

    @Test
    fun `GIVEN a turn that did not fail WHEN trying again THEN nothing is asked of the hub`() =
        runTest(testDispatcher) {
            loadedSession()

            viewModel.onAction(ChatSessionAction.TryAgain)
            advanceUntilIdle()

            assertEquals(TurnState.Idle, viewModel.uiState.value.turnState)
            verify(VerifyMode.exactly(0)) { regenerateAnswerUseCase(any(), any()) }
        }

    // ---- choosing who a new chat talks to ----------------------------------

    private val coordinator =
        AgentPersonality(
            id = "agent-coord",
            slug = "assistant",
            name = "Home Coordinator",
            description = "Schedules, meals, keeping the week straight.",
            avatar = "🏡",
            systemPrompt = "",
            isBuiltin = true,
        )

    private val researcher =
        AgentPersonality(
            id = "agent-research",
            slug = "researcher",
            name = "Academic Researcher",
            description = "Papers, references, reading long PDFs properly.",
            avatar = "📚",
            systemPrompt = "",
            toolPermissions = listOf("searxng_search", "pdf_reader"),
            isBuiltin = true,
        )

    private val scout =
        AgentPersonality(
            id = "agent-scout",
            slug = "scout",
            name = "Hardware Scout",
            avatar = "🔧",
            systemPrompt = "",
            ownerId = "user-liam",
        )

    private fun TestScope.newChatWithAgents(membersListed: Boolean = true) {
        everySuspend { listAgentsUseCase() } returns listOf(coordinator, researcher, scout)
        everySuspend { getCurrentUserUseCase() } returns
            User(id = "user-emma", fullName = "Emma Doyle", isAdmin = true, isActive = true)
        if (membersListed) {
            everySuspend { listHouseholdMembersUseCase() } returns
                listOf(User(id = "user-liam", fullName = "Liam Doyle", isAdmin = false, isActive = true))
        } else {
            everySuspend { listHouseholdMembersUseCase() } throws RuntimeException("members down")
        }
        viewModel.open(null)
        advanceUntilIdle()
    }

    @Test
    fun `GIVEN the hub lists agents WHEN a new chat opens THEN every agent is offered and the Coordinator is chosen`() =
        runTest(testDispatcher) {
            newChatWithAgents()

            val state = viewModel.uiState.value
            assertEquals(listOf("agent-coord", "agent-research", "agent-scout"), state.agents.map { it.id })
            assertEquals(AgentOwner.Member("Liam"), state.agents.last().owner)
            assertEquals("agent-coord", state.selectedAgentId)
            assertEquals("Home Coordinator", state.agentName)
            assertNull(state.agentsProblem)
            assertTrue(state.canChangeAgent)
        }

    @Test
    fun `GIVEN the members cannot be listed WHEN a new chat opens THEN the agents are still offered`() =
        runTest(testDispatcher) {
            newChatWithAgents(membersListed = false)

            val state = viewModel.uiState.value
            assertEquals(3, state.agents.size)
            assertEquals(AgentOwner.Unknown, state.agents.last().owner)
            assertNull(state.agentsProblem)
        }

    @Test
    fun `GIVEN the agent list fails WHEN a new chat opens THEN the Coordinator still greets and the list is marked failed`() =
        runTest(testDispatcher) {
            everySuspend { listAgentsUseCase() } throws RuntimeException("agents down")
            everySuspend { getAgentUseCase("assistant") } returns coordinator

            viewModel.open(null)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(AgentsProblem.NoList, state.agentsProblem)
            assertEquals("agent-coord", state.selectedAgentId)
            assertEquals("Home Coordinator", state.agentName)
            assertEquals(listOf("agent-coord"), state.agents.map { it.id })
            assertNull(state.problem, "a missing list must not block the chat")
        }

    /** Airplane mode: neither the list nor the Coordinator on its own can be had. */
    private fun TestScope.newChatOffline() {
        everySuspend { listAgentsUseCase() } throws ServerOfflineException("no route")
        everySuspend { getAgentUseCase("assistant") } throws ServerOfflineException("no route")
        everySuspend { getCurrentUserUseCase() } returns
            User(id = "user-emma", fullName = "Emma Doyle", isAdmin = true, isActive = true)
        everySuspend { listHouseholdMembersUseCase() } returns emptyList()
        viewModel.open(null)
        advanceUntilIdle()
    }

    @Test
    fun `GIVEN an unreachable hub WHEN a new chat opens THEN no agent is chosen and the hub is unreachable`() =
        runTest(testDispatcher) {
            newChatOffline()

            val state = viewModel.uiState.value
            assertNull(state.selectedAgentId)
            assertEquals("", state.agentName)
            assertEquals(AgentsProblem.Unreachable, state.agentsProblem)
        }

    @Test
    fun `GIVEN a new chat WHEN another agent is picked THEN the greeting becomes theirs`() =
        runTest(testDispatcher) {
            newChatWithAgents()

            viewModel.onAction(ChatSessionAction.SelectAgent("agent-research"))

            val state = viewModel.uiState.value
            assertEquals("agent-research", state.selectedAgentId)
            assertEquals("Academic Researcher", state.agentName)
            assertEquals("📚", state.agentAvatar)
            assertEquals("Papers, references, reading long PDFs properly.", state.agentTagline)
        }

    // ---- a chat that opens with its first message ---------------------------

    private val editDinner = "I want to change “Dinner together” on Thu 7 Jan at 19:30."

    /** The hub lists its agents, starts chats and answers them. */
    private fun hubAnswers() {
        everySuspend { listAgentsUseCase() } returns listOf(researcher, coordinator)
        everySuspend { createSessionUseCase(any(), any(), any()) } returns
            ConversationSession(id = "s-1", userId = "u-1")
        every { streamChatTurnUseCase("s-1", any(), any()) } returns
            flowOf(ChatStreamEvent.Done(messageId = "m-1", assistantContent = "What should change?"))
    }

    @Test
    fun `GIVEN a new chat with a first message WHEN it opens THEN the message is sent to the default agent`() =
        runTest(testDispatcher) {
            hubAnswers()

            viewModel.open(null, firstMessage = editDinner)
            advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(1)) { createSessionUseCase("agent-coord", any(), any()) }
            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase("s-1", editDinner, any()) }
            assertEquals("", viewModel.uiState.value.composerText)
        }

    @Test
    fun `GIVEN a new chat with a first message WHEN its agent isn't chosen yet THEN the words wait in the message box`() =
        runTest(testDispatcher) {
            hubAnswers()

            viewModel.open(null, firstMessage = editDinner)

            assertEquals(editDinner, viewModel.uiState.value.composerText)
        }

    @Test
    fun `GIVEN a first message already sent WHEN the chat is shown again THEN it isn't sent twice`() =
        runTest(testDispatcher) {
            hubAnswers()
            viewModel.open(null, firstMessage = editDinner)
            advanceUntilIdle()

            viewModel.open(null, firstMessage = editDinner)
            advanceUntilIdle()

            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase(any(), any(), any()) }
        }

    @Test
    fun `GIVEN a first message sent by hand before the agents load WHEN they load THEN it isn't sent twice`() =
        runTest(testDispatcher) {
            hubAnswers()
            viewModel.open(null, firstMessage = editDinner)

            viewModel.onAction(ChatSessionAction.Send(editDinner))
            advanceUntilIdle()

            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase(any(), any(), any()) }
        }

    @Test
    fun `GIVEN an unreachable hub WHEN a chat with a first message opens THEN it says so and the words stay in the message box`() =
        runTest(testDispatcher) {
            everySuspend { listAgentsUseCase() } throws ServerOfflineException("no route")
            everySuspend { getAgentUseCase("assistant") } throws ServerOfflineException("no route")

            viewModel.open(null, firstMessage = editDinner)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(ChatProblem.StartChat(unreachable = true), state.problem)
            assertEquals(editDinner, state.composerText)
        }

    /** Back from a screen it opened, such as connecting a calendar: the chat is where it was left. */
    @Test
    fun `GIVEN a new chat under way WHEN the screen opens it again THEN it is kept and not started over`() =
        runTest(testDispatcher) {
            newChatWithAgents()
            viewModel.onAction(ChatSessionAction.SelectAgent("agent-research"))

            viewModel.open(null)
            advanceUntilIdle()

            assertEquals("agent-research", viewModel.uiState.value.selectedAgentId)
            verifySuspend(VerifyMode.exactly(1)) { listAgentsUseCase() }
        }

    @Test
    fun `GIVEN an opened chat WHEN the screen opens it again THEN it is not fetched again`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, emptyList())

            viewModel.open("s-1")
            advanceUntilIdle()
            viewModel.open("s-1")
            advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(1)) { getSessionUseCase("s-1") }
        }

    /** A calendar connected from this chat: its fix cards are redrawn from what the hub now says. */
    @Test
    fun `GIVEN an opened chat WHEN it is refreshed THEN it is fetched again`() =
        runTest(testDispatcher) {
            val session = ConversationSession(id = "s-1", userId = "u-1")
            everySuspend { getSessionUseCase("s-1") } returns Pair(session, emptyList())
            viewModel.open("s-1")
            advanceUntilIdle()

            viewModel.refresh()
            advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(2)) { getSessionUseCase("s-1") }
        }

    @Test
    fun `GIVEN a chat on screen WHEN a refresh fails THEN the chat stays and no failure screen shows`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1"), listOf(question))
            viewModel.open("s-1")
            advanceUntilIdle()
            everySuspend { getSessionUseCase("s-1") } throws ServerOfflineException("Server offline")

            viewModel.refresh()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertNull(state.loadFailure)
            assertEquals(listOf(question.id), state.messages.map { it.id })
        }

    @Test
    fun `GIVEN a chat on screen WHEN a refresh can't reach the hub THEN the chat stays and it says it didn't refresh`() =
        runTest(testDispatcher) {
            everySuspend { getSessionUseCase("s-1") } returns
                Pair(ConversationSession(id = "s-1", userId = "u-1"), listOf(question))
            viewModel.open("s-1")
            advanceUntilIdle()
            everySuspend { getSessionUseCase("s-1") } throws ServerOfflineException("Server offline")

            viewModel.refresh()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(ChatProblem.Reload(unreachable = true), state.problem)
            assertEquals(listOf(question.id), state.messages.map { it.id })
        }

    @Test
    fun `GIVEN a new chat nobody has spoken in WHEN it is refreshed THEN nothing is fetched`() =
        runTest(testDispatcher) {
            newChatWithAgents()

            viewModel.refresh()
            advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(0)) { getSessionUseCase(any()) }
        }

    @Test
    fun `GIVEN a picked agent WHEN the first message is sent THEN the chat is created with that agent`() =
        runTest(testDispatcher) {
            newChatWithAgents()
            everySuspend { createSessionUseCase(any(), any(), any()) } returns
                ConversationSession(id = "s-new", userId = "user-emma", agentId = "agent-research")
            every { streamChatTurnUseCase("s-new", "Hi", any()) } returns
                flowOf(ChatStreamEvent.Done(messageId = "m-1", assistantContent = "Hello"))

            viewModel.onAction(ChatSessionAction.SelectAgent("agent-research"))
            viewModel.onAction(ChatSessionAction.Send("Hi"))
            advanceUntilIdle()

            verifySuspend { createSessionUseCase("agent-research", any(), any()) }
            assertFalse(viewModel.uiState.value.canChangeAgent)
        }

    @Test
    fun `GIVEN a new chat WHEN its OFF pill is tapped THEN it will start secret with nothing asked of the hub`() =
        runTest(testDispatcher) {
            newChatWithAgents()

            viewModel.onAction(ChatSessionAction.TurnOnSecret)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isSecret)
            assertEquals(listOf(SecretPart(from = 0)), state.secretParts)
            verifySuspend(VerifyMode.not) { toggleSecretModeUseCase(any(), any()) }
        }

    @Test
    fun `GIVEN a new chat set to start secret WHEN its ON pill is tapped THEN it turns back off at once with no sheet`() =
        runTest(testDispatcher) {
            newChatWithAgents()
            viewModel.onAction(ChatSessionAction.TurnOnSecret)
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.TurnOffSecret)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isSecret)
            assertFalse(state.askingToTurnOffSecret)
            assertEquals(emptyList(), state.secretParts)
            verifySuspend(VerifyMode.not) { asksBeforeSecretOff() }
        }

    @Test
    fun `GIVEN a new chat set to start secret WHEN the first message is sent THEN the chat is created secret`() =
        runTest(testDispatcher) {
            newChatWithAgents()
            everySuspend { createSessionUseCase(any(), any(), any()) } returns
                ConversationSession(id = "s-new", userId = "user-emma", agentId = "agent-coord", isSecret = true)
            every { streamChatTurnUseCase("s-new", "Hi", any()) } returns
                flowOf(ChatStreamEvent.Done(messageId = "m-1", assistantContent = "Hello"))
            viewModel.onAction(ChatSessionAction.TurnOnSecret)
            advanceUntilIdle()

            viewModel.onAction(ChatSessionAction.Send("Hi"))
            advanceUntilIdle()

            verifySuspend { createSessionUseCase("agent-coord", any(), true) }
            assertEquals(listOf(SecretPart(from = 0)), viewModel.uiState.value.secretParts)
        }

    // ---- a first message still creating its chat (#22) ----------------------

    /**
     * A new chat whose first message was sent and is still creating it on the hub: creation waits
     * on the returned gate, so a second tap lands in the window a double tap hit.
     */
    private fun TestScope.newChatStillBeingCreated(startsSecret: Boolean = false): CompletableDeferred<Unit> {
        newChatWithAgents()
        if (startsSecret) viewModel.onAction(ChatSessionAction.TurnOnSecret)
        val gate = CompletableDeferred<Unit>()
        everySuspend { createSessionUseCase(any(), any(), any()) } calls {
            gate.await()
            ConversationSession(id = "s-new", userId = "user-emma", agentId = "agent-coord")
        }
        every { streamChatTurnUseCase("s-new", WEEK_QUESTION, any()) } returns
            flowOf(ChatStreamEvent.Done(messageId = "m-1", assistantContent = "Swimming on Tuesday."))
        viewModel.onAction(ChatSessionAction.Send(WEEK_QUESTION))
        advanceUntilIdle()
        return gate
    }

    /** A new chat whose first message failed to create it: the hub refused once, and takes the next. */
    private fun TestScope.newChatWhoseCreationFailed() {
        newChatWithAgents()
        var creations = 0
        everySuspend { createSessionUseCase(any(), any(), any()) } calls {
            if (creations++ == 0) throw ServerOfflineException("hub down")
            ConversationSession(id = "s-new", userId = "user-emma", agentId = "agent-coord")
        }
        every { streamChatTurnUseCase("s-new", WEEK_QUESTION, any()) } returns
            flowOf(ChatStreamEvent.Done(messageId = "m-1", assistantContent = "Swimming on Tuesday."))
        viewModel.onAction(ChatSessionAction.Send(WEEK_QUESTION))
        advanceUntilIdle()
    }

    @Test
    fun `GIVEN a new chat whose first message is still creating it WHEN Send is tapped again THEN the chat is created once`() =
        runTest(testDispatcher) {
            val gate = newChatStillBeingCreated()

            viewModel.onAction(ChatSessionAction.Send(WEEK_QUESTION))
            gate.complete(Unit)
            advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(1)) { createSessionUseCase(any(), any(), any()) }
        }

    @Test
    fun `GIVEN a new chat whose first message is still creating it WHEN Send is tapped again THEN the question is sent once`() =
        runTest(testDispatcher) {
            val gate = newChatStillBeingCreated()

            viewModel.onAction(ChatSessionAction.Send(WEEK_QUESTION))
            gate.complete(Unit)
            advanceUntilIdle()

            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase(any(), any(), any()) }
            assertEquals(1, viewModel.uiState.value.messages.count { it.role == MessageRole.USER })
        }

    @Test
    fun `GIVEN a new chat whose creation failed WHEN Send is tapped again THEN the chat is created again`() =
        runTest(testDispatcher) {
            newChatWhoseCreationFailed()

            viewModel.onAction(ChatSessionAction.Send(WEEK_QUESTION))
            advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(2)) { createSessionUseCase(any(), any(), any()) }
            assertEquals("s-new", viewModel.uiState.value.session?.id)
        }

    @Test
    fun `GIVEN a new chat whose first message is still creating it WHEN another agent is picked THEN the first agent stays chosen`() =
        runTest(testDispatcher) {
            newChatStillBeingCreated()

            viewModel.onAction(ChatSessionAction.SelectAgent("agent-research"))

            val state = viewModel.uiState.value
            assertEquals("agent-coord", state.selectedAgentId)
            assertFalse(state.canChangeAgent)
        }

    @Test
    fun `GIVEN a new chat whose creation failed WHEN another agent is picked THEN the choice is taken`() =
        runTest(testDispatcher) {
            newChatWhoseCreationFailed()

            viewModel.onAction(ChatSessionAction.SelectAgent("agent-research"))

            assertEquals("agent-research", viewModel.uiState.value.selectedAgentId)
        }

    @Test
    fun `GIVEN a new chat whose first message is still creating it WHEN its OFF pill is tapped THEN it does not turn secret`() =
        runTest(testDispatcher) {
            newChatStillBeingCreated()

            viewModel.onAction(ChatSessionAction.TurnOnSecret)

            assertFalse(viewModel.uiState.value.startsSecret)
        }

    @Test
    fun `GIVEN a new chat set to start secret whose first message is still creating it WHEN its ON pill is tapped THEN it stays secret`() =
        runTest(testDispatcher) {
            newChatStillBeingCreated(startsSecret = true)

            viewModel.onAction(ChatSessionAction.TurnOffSecret)

            assertTrue(viewModel.uiState.value.startsSecret)
        }

    @Test
    fun `GIVEN a chat that has started WHEN another agent is picked THEN nothing changes`() =
        runTest(testDispatcher) {
            loadedSession()
            val before = viewModel.uiState.value

            viewModel.onAction(ChatSessionAction.SelectAgent("agent-research"))

            assertEquals(before, viewModel.uiState.value)
        }

    @Test
    fun `GIVEN the list failed WHEN asked again THEN the agents arrive and the choice is kept`() =
        runTest(testDispatcher) {
            everySuspend { listAgentsUseCase() } throws RuntimeException("agents down")
            everySuspend { getAgentUseCase("assistant") } returns coordinator
            viewModel.open(null)
            advanceUntilIdle()

            everySuspend { listAgentsUseCase() } returns listOf(coordinator, researcher, scout)
            viewModel.onAction(ChatSessionAction.RetryAgents)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertNull(state.agentsProblem)
            assertEquals(3, state.agents.size)
            assertEquals("agent-coord", state.selectedAgentId)
        }

    @Test
    fun `GIVEN a new chat that opened with no agent WHEN the agents load on Try again THEN the Coordinator is chosen and named`() =
        runTest(testDispatcher) {
            newChatOffline()

            everySuspend { listAgentsUseCase() } returns listOf(researcher, coordinator, scout)
            viewModel.onAction(ChatSessionAction.RetryAgents)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("agent-coord", state.selectedAgentId)
            assertEquals("Home Coordinator", state.agentName)
            assertEquals(coordinator.avatar, state.agentAvatar)
            assertEquals(coordinator.description, state.agentTagline)
        }

    @Test
    fun `GIVEN a new chat that opened with no agent WHEN Try again fails for another reason THEN it says the hub answered without the list`() =
        runTest(testDispatcher) {
            newChatOffline()

            everySuspend { listAgentsUseCase() } throws RuntimeException("agents down")
            viewModel.onAction(ChatSessionAction.RetryAgents)
            advanceUntilIdle()

            assertEquals(AgentsProblem.NoList, viewModel.uiState.value.agentsProblem)
        }

    @Test
    fun `GIVEN a new chat that opened with no agent WHEN the first message starts it THEN the chat is named after the Coordinator`() =
        runTest(testDispatcher) {
            newChatOffline()
            everySuspend { listAgentsUseCase() } returns listOf(coordinator, researcher, scout)
            everySuspend { createSessionUseCase(any(), any(), any()) } returns
                ConversationSession(id = "s-new", userId = "user-emma", agentId = "agent-coord")
            every { streamChatTurnUseCase("s-new", "Hi", any()) } returns
                flowOf(ChatStreamEvent.Done(messageId = "m-1", assistantContent = "Hello"))

            viewModel.onAction(ChatSessionAction.Send("Hi"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            verifySuspend { createSessionUseCase("agent-coord", any(), any()) }
            assertEquals("agent-coord", state.selectedAgentId)
            assertEquals("Home Coordinator", state.agentName)
            assertEquals(3, state.agents.size)
            assertNull(state.agentsProblem)
        }

    // ---- which dates of a repeating event (repeating events) ---------------

    private val gymMove =
        dinner.copy(
            toolCallId = "c4",
            action = ToolAction.Update,
            details =
                ProposalDetails.CalendarEvent(
                    title = "Gym",
                    start = EventMoment(2026, 10, 6, hour = 8, minute = 0),
                    end = null,
                    allDay = false,
                    scope = EventScope.OnlyThis,
                ),
        )
    private val gymMoveOnwards =
        (gymMove.details as ProposalDetails.CalendarEvent).copy(
            scope = EventScope.ThisAndFollowing,
        )

    @Test
    fun `GIVEN the member picked this and following WHEN the card is approved THEN the hub gets the pick`() =
        runTest(testDispatcher) {
            openPaused(gymMove)
            every { decideToolProposalUseCase("s-1", "c4", true, gymMoveOnwards) } returns
                flowOf(ChatStreamEvent.Accepted, ChatStreamEvent.Done(messageId = "m-2", assistantContent = "Moved."))

            viewModel.onAction(ChatSessionAction.Decide("c4", approved = true, edited = gymMoveOnwards))
            advanceUntilIdle()

            verify { decideToolProposalUseCase("s-1", "c4", true, gymMoveOnwards) }
        }

    @Test
    fun `GIVEN the member picked this and following WHEN the ticked card is approved THEN the pick goes with it`() =
        runTest(testDispatcher) {
            openPaused(gymMove)
            settingsSave()
            every { decideToolProposalUseCase("s-1", "c4", true, gymMoveOnwards) } returns
                flowOf(ChatStreamEvent.Accepted, ChatStreamEvent.Done(messageId = "m-2", assistantContent = "Moved."))

            viewModel.onAction(ChatSessionAction.ApproveAutomatically("c4", edited = gymMoveOnwards))
            advanceUntilIdle()

            verifySuspend { setToolApprovalUseCase("calendar_write", ToolAction.Update, true) }
            verify { decideToolProposalUseCase("s-1", "c4", true, gymMoveOnwards) }
        }

    // ---- the ways out of the chat, and the look-over sheet ------------------------------

    @Test
    fun `GIVEN an open chat WHEN the member goes back THEN the screen is told to leave`() =
        runTest(testDispatcher) {
            viewModel.events.test {
                viewModel.onAction(ChatSessionAction.Back)

                assertEquals(ChatSessionEvent.Back, awaitItem())
            }
        }

    @Test
    fun `GIVEN a step that needs a calendar WHEN the member taps connect THEN the screen is told to connect one`() =
        runTest(testDispatcher) {
            viewModel.events.test {
                viewModel.onAction(ChatSessionAction.ConnectCalendar)

                assertEquals(ChatSessionEvent.ConnectCalendar, awaitItem())
            }
        }

    @Test
    fun `GIVEN a locked secret part WHEN the member taps Unlock THEN the screen asks for the PIN with nothing to send after`() =
        runTest(testDispatcher) {
            viewModel.events.test {
                viewModel.onAction(ChatSessionAction.Unlock)

                assertEquals(ChatSessionEvent.UnlockSecretChats(thenSend = false), awaitItem())
            }
        }

    /** An open chat with nothing in it yet, whose hub answers [WEEK_QUESTION]. */
    private fun TestScope.openChatAnsweringTheWeek() {
        everySuspend { getSessionUseCase("s-1") } returns
            Pair(ConversationSession(id = "s-1", userId = "u-1"), emptyList())
        every { streamChatTurnUseCase("s-1", WEEK_QUESTION, any()) } returns
            flowOf(ChatStreamEvent.Done(messageId = "m-2", assistantContent = "Swimming on Tuesday."))
        viewModel.loadSession("s-1")
        advanceUntilIdle()
    }

    /** An open chat where [question] did not reach the hub; sent again, it is answered. Returns its failed copy. */
    private fun TestScope.notSent(question: String = WEEK_QUESTION): ChatMessage {
        var tries = 0
        every { streamChatTurnUseCase("s-1", question, any()) } calls {
            if (tries++ == 0) {
                flow { throw ServerOfflineException("Network unavailable") }
            } else {
                flowOf(ChatStreamEvent.Done(messageId = "m-$question", assistantContent = "Answer to $question"))
            }
        }
        viewModel.onAction(ChatSessionAction.Send(question))
        advanceUntilIdle()
        return viewModel.uiState.value.messages.last { it.role == MessageRole.USER && it.content == question }
    }

    @Test
    fun `GIVEN a question that never reached the hub WHEN Retry is tapped THEN the chat shows it once and it is sent`() =
        runTest(testDispatcher) {
            loadedSession()
            val failed = notSent()

            viewModel.onAction(ChatSessionAction.Retry(failed.id))
            advanceUntilIdle()

            val messages = viewModel.uiState.value.messages
            val asked = messages.single { it.role == MessageRole.USER && it.content == WEEK_QUESTION }
            assertEquals(MessageStatus.SENT, asked.status)
            assertEquals("Answer to $WEEK_QUESTION", messages[messages.indexOf(asked) + 1].content)
        }

    @Test
    fun `GIVEN two questions that never reached the hub WHEN the older is retried THEN only it goes and the other still offers Retry`() =
        runTest(testDispatcher) {
            loadedSession()
            val older = notSent(WEEK_QUESTION)
            notSent("Dinner Saturday?")

            viewModel.onAction(ChatSessionAction.Retry(older.id))
            advanceUntilIdle()

            val users = viewModel.uiState.value.messages.filter { it.role == MessageRole.USER }
            assertEquals(listOf("Dinner Saturday?", WEEK_QUESTION), users.map { it.content })
            assertEquals(listOf(MessageStatus.FAILED_OFFLINE, MessageStatus.SENT), users.map { it.status })
            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase("s-1", "Dinner Saturday?", any()) }
        }

    @Test
    fun `GIVEN a sent question WHEN Retry is sent for it THEN nothing is sent`() =
        runTest(testDispatcher) {
            openChatAnsweringTheWeek()
            viewModel.onAction(ChatSessionAction.Send(WEEK_QUESTION))
            advanceUntilIdle()
            val before = viewModel.uiState.value.messages
            val sent = before.single { it.role == MessageRole.USER }

            viewModel.onAction(ChatSessionAction.Retry(sent.id))
            advanceUntilIdle()

            assertEquals(before, viewModel.uiState.value.messages)
            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase("s-1", WEEK_QUESTION, any()) }
        }

    @Test
    fun `GIVEN no such message WHEN Retry is sent for it THEN nothing is sent`() =
        runTest(testDispatcher) {
            openChatAnsweringTheWeek()

            viewModel.onAction(ChatSessionAction.Retry("unknown"))
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.messages.isEmpty())
            verify(VerifyMode.not) { streamChatTurnUseCase(any(), any(), any()) }
        }

    @Test
    fun `GIVEN a card waiting WHEN a failed question is retried THEN it stays failed and its words go to the composer`() =
        runTest(testDispatcher) {
            loadedSession()
            val failed = notSent()
            every { streamChatTurnUseCase("s-1", "Dinner Saturday?", any()) } returns
                flowOf(
                    ChatStreamEvent.Accepted,
                    ChatStreamEvent.ToolApprovalProposal("c1", "calendar_write", ToolAction.Create, dinner.details),
                    ChatStreamEvent.AwaitingApproval(
                        messageId = "m-2",
                        assistantContent = "I can add it now.",
                        parts = pausedAnswer(dinner).parts,
                    ),
                )
            viewModel.onAction(ChatSessionAction.Send("Dinner Saturday?"))
            advanceUntilIdle()
            val before = viewModel.uiState.value.messages

            viewModel.onAction(ChatSessionAction.Retry(failed.id))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(before, state.messages)
            assertEquals(MessageStatus.FAILED_OFFLINE, state.messages.single { it.id == failed.id }.status)
            assertTrue(state.holdingForCard)
            assertEquals(WEEK_QUESTION, state.composerText)
        }

    @Test
    fun `GIVEN an answer still streaming WHEN a failed question is retried THEN nothing changes`() =
        runTest(testDispatcher) {
            loadedSession()
            val failed = notSent()
            every { streamChatTurnUseCase("s-1", "Dinner Saturday?", any()) } returns
                flow {
                    emit(ChatStreamEvent.Delta("Let me look"))
                    awaitCancellation()
                }
            viewModel.onAction(ChatSessionAction.Send("Dinner Saturday?"))
            advanceUntilIdle()
            val before = viewModel.uiState.value

            viewModel.onAction(ChatSessionAction.Retry(failed.id))
            advanceUntilIdle()

            assertEquals(before, viewModel.uiState.value)
            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase("s-1", WEEK_QUESTION, any()) }
        }

    @Test
    fun `GIVEN a fixed step WHEN the member asks the question again THEN it goes`() =
        runTest(testDispatcher) {
            openChatAnsweringTheWeek()

            viewModel.onAction(ChatSessionAction.AskAgain(WEEK_QUESTION))
            advanceUntilIdle()

            verify(VerifyMode.exactly(1)) { streamChatTurnUseCase("s-1", WEEK_QUESTION, any()) }
        }

    @Test
    fun `GIVEN a looked-over chat WHEN the member taps its quiet line THEN the sheet opens`() =
        runTest(testDispatcher) {
            viewModel.onAction(ChatSessionAction.OpenLookedOver)

            assertTrue(viewModel.uiState.value.lookingOver)
        }

    @Test
    fun `GIVEN the look-over sheet open WHEN it is closed THEN it is no longer open`() =
        runTest(testDispatcher) {
            viewModel.onAction(ChatSessionAction.OpenLookedOver)

            viewModel.onAction(ChatSessionAction.CloseLookedOver)

            assertFalse(viewModel.uiState.value.lookingOver)
        }

    @Test
    fun `GIVEN the look-over sheet open WHEN the member asks for all memories THEN the sheet closes`() =
        runTest(testDispatcher) {
            viewModel.onAction(ChatSessionAction.OpenLookedOver)

            viewModel.onAction(ChatSessionAction.AllMemories)

            assertFalse(viewModel.uiState.value.lookingOver)
        }

    @Test
    fun `GIVEN the look-over sheet open WHEN the member asks for all memories THEN the screen is told to open them`() =
        runTest(testDispatcher) {
            viewModel.events.test {
                viewModel.onAction(ChatSessionAction.AllMemories)

                assertEquals(ChatSessionEvent.AllMemories, awaitItem())
            }
        }

    @Test
    fun `GIVEN a memory stored months ago WHEN its age is asked THEN it is counted in months`() {
        val fixed =
            object : Clock {
                override fun now() = Instant.parse("2026-10-18T09:00:00Z")
            }
        val viewModel = viewModelWith(clock = fixed)

        assertEquals(MemoryAge.Month(3), viewModel.cardTimes.memoryAge(Instant.parse("2026-03-04T10:00:00Z")))
    }

    @Test
    fun `GIVEN a memory stored late on the 17th in UTC WHEN its age is asked THEN it is today in the phones own days`() {
        val fixed =
            object : Clock {
                override fun now() = Instant.parse("2026-10-18T09:00:00Z")
            }
        val viewModel = viewModelWith(clock = fixed)

        // 23:30Z on the 17th is already the 18th an hour ahead of UTC.
        assertEquals(MemoryAge.Today, viewModel.cardTimes.memoryAge(Instant.parse("2026-10-17T23:30:00Z")))
    }

    @Test
    fun `GIVEN a card about a memory rebuilt from its event WHEN its time is asked THEN it is the phones own day and clock`() {
        val viewModel = viewModelWith()

        // 18:30Z reads 19:30 an hour ahead of UTC.
        assertEquals(
            LocalEventTime(isoDay = 1, day = 19, month = 10, time = LocalTime(19, 30)),
            viewModel.cardTimes.eventTime(EventTime(startsAt = Instant.parse("2026-10-19T18:30:00Z"), allDay = false)),
        )
    }

    @Test
    fun `GIVEN a card about an all-day event memory WHEN its time is asked THEN it is only the date`() {
        val viewModel = viewModelWith()

        assertEquals(
            LocalEventTime(isoDay = 5, day = 23, month = 10, time = null),
            viewModel.cardTimes.eventTime(EventTime(startsAt = Instant.parse("2026-10-23T00:00:00Z"), allDay = true)),
        )
    }

    private companion object {
        /** The phone is an hour ahead of UTC, so 10:52Z reads 11:52. */
        const val ONE_HOUR = 3_600

        const val WEEK_QUESTION = "What's on this week?"
    }
}
