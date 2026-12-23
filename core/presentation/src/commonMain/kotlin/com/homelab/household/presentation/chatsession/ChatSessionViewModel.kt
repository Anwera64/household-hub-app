package com.homelab.household.presentation.chatsession

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homelab.household.domain.exception.ApprovalPendingException
import com.homelab.household.domain.exception.SecretLockedException
import com.homelab.household.domain.exception.ServerOfflineException
import com.homelab.household.domain.model.AgentPersonality
import com.homelab.household.domain.model.AnswerPart
import com.homelab.household.domain.model.ChatMessage
import com.homelab.household.domain.model.ChatStreamEvent
import com.homelab.household.domain.model.ConversationSession
import com.homelab.household.domain.model.DeviceTimeZone
import com.homelab.household.domain.model.EventTime
import com.homelab.household.domain.model.HubTool
import com.homelab.household.domain.model.MessageRole
import com.homelab.household.domain.model.MessageStatus
import com.homelab.household.domain.model.ProposalDetails
import com.homelab.household.domain.model.ProposalStatus
import com.homelab.household.domain.model.ToolSummary
import com.homelab.household.domain.model.TurnFailureReason
import com.homelab.household.domain.model.alwaysAsks
import com.homelab.household.domain.model.withEdit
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
import com.homelab.household.domain.util.runCatchingSafe
import com.homelab.household.presentation.memories.LocalEventTime
import com.homelab.household.presentation.memories.LocalTime
import com.homelab.household.presentation.memories.MemoryAge
import com.homelab.household.presentation.memories.localEventTime
import com.homelab.household.presentation.memories.localTime
import com.homelab.household.presentation.memories.memoryAge
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlin.time.TimeMark
import kotlin.time.TimeSource

class ChatSessionViewModel(
    private val streamChatTurnUseCase: StreamChatTurnUseCase,
    private val getSessionUseCase: GetSessionUseCase,
    private val listAgentsUseCase: ListAgentsUseCase,
    private val createSessionUseCase: CreateSessionUseCase,
    private val regenerateAnswerUseCase: RegenerateAnswerUseCase,
    private val resumeTurnUseCase: ResumeTurnUseCase,
    private val decideToolProposalUseCase: DecideToolProposalUseCase,
    private val toggleSecretModeUseCase: ToggleSecretModeUseCase,
    private val declineSecretOfferUseCase: DeclineSecretOfferUseCase,
    /** Finds the Coordinator by its slug when the whole list cannot be had. */
    private val getAgentUseCase: GetAgentUseCase,
    /** Tells "yours" apart from someone else's agent in the picker. */
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    /** Names the owner of someone else's agent in the picker. */
    private val listHouseholdMembersUseCase: ListHouseholdMembersUseCase,
    /** Makes a write automatic from its card's checkbox, and asks again on Undo. */
    private val setToolApprovalUseCase: SetToolApprovalUseCase,
    /** Reads the quiet "Looked over" line's time on the phone's own clock. */
    private val deviceTimeZone: DeviceTimeZone,
    /** Times each stretch of thinking for the answer's "Thought for N s". Injected so a test can move it. */
    private val timeSource: TimeSource = TimeSource.Monotonic,
    /** Ages the stored memory a Remember or Forget card shows: "March", "last week". */
    private val clock: Clock = Clock.System,
    /** Whether the ON pill asks before turning Secret Mode off, or the member said not to. */
    private val asksBeforeSecretOff: AsksBeforeSecretOffUseCase = AsksBeforeSecretOffUseCase { true },
    /** "Don't ask again" on that sheet, for this member on this phone. */
    private val stopAskingBeforeSecretOff: StopAskingBeforeSecretOffUseCase = StopAskingBeforeSecretOffUseCase {},
    /** Tells the secret lock the member is here: typing and sending have no touch to report it. */
    private val onMemberInput: () -> Unit = {},
    /** Each time secret chats lock again: idle, the app leaving the screen, signing out. */
    secretLocks: Flow<Unit> = emptyFlow(),
    /**
     * Whether the phone holds an unlock that opens this chat: the PIN's, or its own. The same
     * answer the hub gets, so a send it would refuse asks for the PIN before going out.
     */
    private val opensSecretChat: (sessionId: String) -> Boolean = { true },
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChatSessionUiState())
    val uiState: StateFlow<ChatSessionUiState> = _uiState.asStateFlow()

    private val _events = Channel<ChatSessionEvent>(Channel.BUFFERED)

    /** The ways out of the chat, once each. */
    val events: Flow<ChatSessionEvent> = _events.receiveAsFlow()

    /** Everything the member does on the screen. */
    fun onAction(action: ChatSessionAction) {
        when (action) {
            is ChatSessionAction.ComposerTextChanged -> composerTextChanged(action.text)
            is ChatSessionAction.Send -> sendMessage(action.text)
            is ChatSessionAction.Retry -> retry(action.messageId)
            is ChatSessionAction.AskAgain -> sendMessage(action.question)
            ChatSessionAction.TryAgain -> regenerate()
            ChatSessionAction.Back -> leave(ChatSessionEvent.Back)
            is ChatSessionAction.SelectAgent -> selectAgent(action.agentId)
            ChatSessionAction.RetryAgents -> retryAgents()
            is ChatSessionAction.Decide -> decide(action.toolCallId, action.approved, action.edited)
            is ChatSessionAction.ApproveAutomatically -> approveAutomatically(action.toolCallId, action.edited)
            ChatSessionAction.UndoAutomatic -> undoAutomatic()
            ChatSessionAction.ConnectCalendar -> leave(ChatSessionEvent.ConnectCalendar)
            ChatSessionAction.OpenLookedOver -> _uiState.update { it.copy(lookingOver = true) }
            ChatSessionAction.CloseLookedOver -> closeLookedOver()
            ChatSessionAction.AllMemories -> allMemories()
            ChatSessionAction.TurnOnSecret -> toggleSecret(true)
            ChatSessionAction.TurnOffSecret -> secretPillTapped()
            ChatSessionAction.KeepSecret -> keepSecret()
            is ChatSessionAction.ConfirmSecretOff -> turnOffSecret(action.dontAskAgain)
            ChatSessionAction.AcceptSecretOffer -> acceptSecretOffer()
            ChatSessionAction.DeclineSecretOffer -> declineSecretOffer()
            ChatSessionAction.Unlock -> leave(ChatSessionEvent.UnlockSecretChats(thenSend = false))
            ChatSessionAction.ReloadChat -> reloadChat()
        }
    }

    private fun leave(event: ChatSessionEvent) {
        _events.trySend(event)
    }

    /** The look-over sheet closed: answers made in it change the quiet line, so it is recounted. */
    private fun closeLookedOver() {
        _uiState.update { it.copy(lookingOver = false) }
        refreshLookedOver()
    }

    private fun allMemories() {
        _uiState.update { it.copy(lookingOver = false) }
        leave(ChatSessionEvent.AllMemories)
    }

    /** The chat this screen was opened on, kept for when it is locked and has no session to read. */
    private var openedSessionId: String? = null

    init {
        viewModelScope.launch {
            secretLocks.collect {
                // A stream already running finishes first: the member is reading it.
                _uiState.first { it.canSend }
                foldSecretParts()
                if (_uiState.value.session?.isSecret == true) clearSecretDraft()
            }
        }
    }

    /** Nothing typed or being written in secret stays on screen, or in memory, once the chat locks. */
    private fun clearSecretDraft() {
        _uiState.update { it.copy(composerText = "", streamingMessage = null, parts = emptyList()) }
    }

    /**
     * Each secret part becomes what the hub sends without the unlock: withheld, its words gone from
     * the screen and from memory. The transcript folds it into one locked band.
     */
    private fun foldSecretParts() {
        _uiState.update { state ->
            val secret =
                state.secretParts.flatMap { part -> part.from until (part.until ?: state.messages.size) }.toSet()
            if (secret.isEmpty()) return@update state
            state.copy(
                messages =
                    state.messages.mapIndexed { index, message ->
                        if (index in secret) {
                            message.copy(content = "", parts = emptyList(), isSecret = true, withheld = true)
                        } else {
                            message
                        }
                    },
            ).let { folded -> folded.copy(isLocked = allWithheld(folded.messages)) }
        }
    }

    /** The screen opened the PIN pad a held send asked for. */
    fun pinPadAsked() {
        _uiState.update { it.copy(askingForPinToSend = false) }
    }

    /**
     * The PIN opened secret chats: read this one again, a secret part open in place.
     *
     * [thenSend]: the pad was opened by a send held for the PIN. Once the chat reads, the
     * words still in the composer go, once. If it cannot be read, nothing goes: the words stay
     * with the load error, and Send works again with the unlock the phone keeps.
     */
    fun unlocked(thenSend: Boolean) {
        val sessionId = _uiState.value.session?.id ?: openedSessionId ?: return
        viewModelScope.launch {
            if (!readSession(sessionId) || !thenSend) return@launch
            val words = _uiState.value.composerText
            if (words.isNotBlank()) sendMessage(words)
        }
    }

    /**
     * Numbers the placeholder ids a send carries until the hub answers with a real one.
     *
     * This used to be a clock reading, which is not an identity: two sends close enough together
     * read the same instant, and the pair then shares an id. Both the `Done` and the failure paths
     * find their message by `id`, so a collision lets one answer rewrite the status of every
     * message it collided with. A counter is unique by construction rather than by timing. Reads
     * and writes stay on the main dispatcher, the same one `viewModelScope` and every caller use.
     */
    private var nextTempMessageNumber = 0L

    /** The turn being followed, so coming back to the app can swap a slow wait for a fresh ask. */
    private var followJob: Job? = null

    /** The question the followed turn answers, so a resumed turn still marks it sent. */
    private var followingUserMessageId: String? = null

    /** Why the answer had failed before Try again, put back if Try again can't reach the hub. */
    private var reasonBeforeTryAgain: TurnFailureReason? = null

    private var opened = false

    /** Off the screen: a turn left waiting stops asking until the app comes back. */
    private var backgrounded = false

    /**
     * Opens a conversation, or prepares one that does not exist yet.
     *
     * A null [sessionId] is the hero + : the screen shows the agent's greeting and nothing is
     * created on the hub until the first message is sent, so a chat nobody spoke in is never left
     * behind. It starts with the built-in Coordinator; [selectAgent] can change that until the
     * first message, after which the session is bound to its agent for life.
     *
     * Only the first call opens anything. This ViewModel lives as long as its screen's place in
     * the back stack, so a later call is the screen coming back from one it opened (connecting a
     * calendar): starting over then would throw away a new chat mid-conversation.
     *
     * A new chat can come with its [firstMessage], from Edit on an event: it waits in the message box
     * and goes, once, as soon as the agent is chosen.
     */
    fun open(
        sessionId: String?,
        firstMessage: String? = null,
    ) {
        if (opened) return
        opened = true
        if (sessionId != null) {
            openedSessionId = sessionId
            loadSession(sessionId)
        } else {
            startNewChat(firstMessage)
        }
    }

    /**
     * Fetches the open conversation again, once, when something outside it changed what the hub
     * saved: a calendar connected from a fix card, which the hub marks on the failed steps. A new
     * chat nobody has spoken in has nothing on the hub to fetch.
     */
    fun refresh() {
        val session = _uiState.value.session ?: return
        loadSession(session.id)
    }

    private fun startNewChat(firstMessage: String?) {
        if (firstMessage != null) _uiState.update { it.copy(composerText = firstMessage) }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, problem = null) }
            // A list that cannot be had is not a chat that cannot start: the Coordinator is fetched
            // on its own, and the picker says what went missing.
            val listing = runCatchingSafe { listAgentsUseCase() }
            val listed = listing.getOrNull()
            val agent =
                if (listed != null) {
                    listed.defaultChoice()
                } else {
                    runCatchingSafe { getAgentUseCase(BUILT_IN_AGENT_SLUG) }.getOrNull()
                }
            val choices = choicesFor(listed ?: listOfNotNull(agent))
            _uiState.update {
                it
                    .copy(
                        isLoading = false,
                        session = null,
                        messages = emptyList(),
                        agents = choices,
                        agentsProblem = listing.exceptionOrNull()?.toAgentsProblem(),
                    ).choosing(agent)
            }
            // Gone from the box is already sent, and other words in it are the member's to send.
            if (firstMessage != null && _uiState.value.composerText == firstMessage) sendMessage(firstMessage)
        }
    }

    /**
     * Who is signed in and who else lives here only decide the owner chip, so either failing
     * leaves the cards without it rather than without the cards.
     */
    private suspend fun choicesFor(agents: List<AgentPersonality>): List<AgentChoice> {
        if (agents.isEmpty()) return emptyList()
        val myId = runCatchingSafe { getCurrentUserUseCase() }.getOrNull()?.id
        val membersById =
            runCatchingSafe { listHouseholdMembersUseCase() }
                .getOrNull()
                .orEmpty()
                .associateBy { it.id }
        return agents.map { it.toAgentChoice(myId, membersById) }
    }

    /**
     * Starts the new chat with another agent. Ignored once the chat exists: a conversation keeps
     * the agent it was started with (design notes §4).
     */
    private fun selectAgent(agentId: String) {
        _uiState.update { state ->
            val choice = state.agents.firstOrNull { it.id == agentId }
            if (!state.canChangeAgent || choice == null) {
                state
            } else {
                state.copy(
                    selectedAgentId = choice.id,
                    agentName = choice.name,
                    agentAvatar = choice.avatar,
                    agentTagline = choice.tagline,
                )
            }
        }
    }

    /** Asks for the list again after it failed. Whatever is chosen stays chosen. */
    private fun retryAgents() {
        viewModelScope.launch {
            val listing = runCatchingSafe { listAgentsUseCase() }
            val listed = listing.getOrElse { e ->
                _uiState.update { it.copy(agentsProblem = e.toAgentsProblem()) }
                return@launch
            }
            val choices = choicesFor(listed)
            _uiState.update { state ->
                val withList = state.copy(agents = choices, agentsProblem = null)
                // A chat that opened with nobody to talk to gets the agent it would have had.
                if (state.selectedAgentId == null) withList.choosing(listed.defaultChoice()) else withList
            }
        }
    }

    /** The agent a new chat starts with unless another is picked: the Coordinator, else the first listed. */
    private fun List<AgentPersonality>.defaultChoice(): AgentPersonality? =
        firstOrNull { it.slug == BUILT_IN_AGENT_SLUG } ?: firstOrNull()

    /** Makes [agent] the one the new chat talks to, and the one its greeting and header name. */
    private fun ChatSessionUiState.choosing(agent: AgentPersonality?): ChatSessionUiState =
        copy(
            selectedAgentId = agent?.id,
            agentName = agent?.name.orEmpty(),
            agentAvatar = agent?.avatar.orEmpty(),
            agentTagline = agent?.description.orEmpty(),
        )

    private fun Throwable.toAgentsProblem(): AgentsProblem =
        if (this is ServerOfflineException) AgentsProblem.Unreachable else AgentsProblem.NoList

    /**
     * One more try at the list for a new chat that opened with nobody to talk to: the default agent
     * is chosen and named, and a picker opened afterwards shows the fresh list. Throws as the list
     * does.
     */
    private suspend fun defaultAgent(): AgentPersonality? {
        val listed = listAgentsUseCase()
        val agent = listed.defaultChoice()
        val choices = choicesFor(listed)
        _uiState.update { it.copy(agents = choices, agentsProblem = null).choosing(agent) }
        return agent
    }

    /**
     * After the look-over sheet closes: its answers and removals change the line's counts, so only
     * the line is taken from a fresh fetch. The transcript is left as it is.
     */
    private var shownBefore = false

    /**
     * Each time the chat is on screen. Coming back to it, from the memory page or Changes to check,
     * may follow answers made there, so the quiet line is asked for again; the first showing is
     * already loading.
     */
    fun onShown() {
        if (shownBefore) refreshLookedOver()
        shownBefore = true
    }

    private fun refreshLookedOver() {
        val sessionId = _uiState.value.session?.id ?: return
        viewModelScope.launch {
            runCatchingSafe { getSessionUseCase(sessionId) }.onSuccess { (fresh, _) ->
                _uiState.update { state ->
                    state.copy(
                        session = state.session?.copy(lookedOver = fresh.lookedOver),
                        lookedOverAt = lookedOverAt(fresh),
                    )
                }
            }
        }
    }

    /** The times a Remember or Forget card says, on the phone's own clock. */
    val cardTimes: CardTimes =
        object : CardTimes {
            @OptIn(ExperimentalTime::class)
            override fun memoryAge(at: Instant): MemoryAge {
                val now = clock.now()
                return memoryAge(at, now, deviceTimeZone.offsetSecondsAt(now))
            }

            @OptIn(ExperimentalTime::class)
            override fun eventTime(event: EventTime): LocalEventTime =
                localEventTime(event.startsAt, deviceTimeZone.offsetSecondsAt(event.startsAt), event.allDay)
        }

    @OptIn(ExperimentalTime::class)
    private fun lookedOverAt(session: ConversationSession): LocalTime? =
        session.lookedOver?.at?.let { at -> localTime(at, deviceTimeZone.offsetSecondsAt(at)) }

    fun loadSession(sessionId: String) {
        viewModelScope.launch { readSession(sessionId) }
    }

    /**
     * Try again on a chat that couldn't load. The failure stays on screen until the read answers,
     * and a tap while it is still reading is let go.
     */
    private fun reloadChat() {
        val sessionId = openedSessionId ?: return
        if (_uiState.value.isLoading) return
        loadSession(sessionId)
    }

    /** Reads the chat from the hub onto the screen. False when it could not be read: the error says why. */
    private suspend fun readSession(sessionId: String): Boolean {
        _uiState.update { it.copy(isLoading = true, problem = null) }
        try {
            val (session, messages) = getSessionUseCase(sessionId)
            // The agent is chrome, not the conversation: failing to name it must not stop the
            // transcript being read.
            val agent =
                runCatchingSafe { listAgentsUseCase() }
                    .getOrNull()
                    ?.firstOrNull { it.id == session.agentId }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    loadFailure = null,
                    session = session,
                    lookedOverAt = lookedOverAt(session),
                    messages = messages,
                    agentName = agent?.name ?: session.agentName.orEmpty(),
                    agentAvatar = agent?.avatar ?: session.agentAvatar.orEmpty(),
                    agentTagline = agent?.description.orEmpty(),
                    isLocked = allWithheld(messages),
                    secretParts = secretParts(messages, secretNow = session.isSecret),
                    // A card left waiting is still waiting: the chat reopens on it.
                    turnState = if (session.awaitingApproval) TurnState.AwaitingApproval else it.turnState,
                )
            }
            pickUpUnansweredQuestion(session, messages)
            return true
        } catch (e: SecretLockedException) {
            // A hub that reads a secret chat whole refuses it all: everything in it is secret.
            // Locked is a state of the chat, not a failure.
            _uiState.update {
                it.copy(isLoading = false, loadFailure = null, isLocked = true, messages = emptyList())
            }
            return false
        } catch (e: Throwable) {
            _uiState.update {
                if (it.session == null && !it.isLocked) {
                    // Nothing of the chat is on screen yet: the screen says why in its place, rather
                    // than drawing a new chat that a Send would create.
                    it.copy(
                        isLoading = false,
                        loadFailure = if (e is ServerOfflineException) LoadFailure.Unreachable else LoadFailure.Failed,
                    )
                } else {
                    it.copy(
                        isLoading = false,
                        problem = ChatProblem.Reload(unreachable = e is ServerOfflineException),
                    )
                }
            }
            return false
        }
    }

    private fun composerTextChanged(text: String) {
        onMemberInput()
        _uiState.update { it.copy(composerText = text) }
    }

    /**
     * A question that never reached the hub goes again, as any new question, at the end of the chat.
     * The failed copy goes only once the new one is on its way: if Send is busy, a card waits or the
     * PIN comes first, it stays, still offering Retry.
     */
    private fun retry(messageId: String) {
        val failed =
            _uiState.value.messages.firstOrNull {
                it.id == messageId && it.status in setOf(MessageStatus.FAILED_OFFLINE, MessageStatus.FAILED_ERROR)
            } ?: return
        val shownBefore = _uiState.value.messages.size
        sendMessage(failed.content)
        if (_uiState.value.messages.size > shownBefore) {
            _uiState.update { state -> state.copy(messages = state.messages.filterNot { it.id == messageId }) }
        }
    }

    private fun sendMessage(content: String) {
        onMemberInput()
        if (!_uiState.value.canSend) return

        // A card is waiting, and the hub would refuse the message. Nothing is sent and nothing is
        // declined on the member's behalf: the text stays where it is and the screen says why.
        if (_uiState.value.turnState == TurnState.AwaitingApproval) {
            _uiState.update { it.copy(holdingForCard = true, composerText = content) }
            return
        }

        val existing = _uiState.value.session
        // Secret Mode on and nothing on this phone opens the chat: the hub would refuse the words.
        // The pad comes first, and nothing is drawn as sent. A new chat has no such check: starting
        // one secret hands back its own unlock.
        if (existing != null && existing.isSecret && !opensSecretChat(existing.id)) {
            _uiState.update { it.copy(composerText = content, askingForPinToSend = true) }
            return
        }

        if (existing == null) {
            // The conversation is created by the first thing said in it, not by opening the screen.
            // Marked before the launch, so a second tap in the same frame already finds Send busy.
            _uiState.update { it.copy(isStartingChat = true) }
            viewModelScope.launch {
                try {
                    // The chosen agent, or — if opening could not find even the Coordinator — one
                    // more try now that the hub may be back.
                    val agentId =
                        _uiState.value.selectedAgentId
                            ?: defaultAgent()?.id
                            ?: error("No agent to talk to")
                    val created = createSessionUseCase(agentId = agentId, isSecret = _uiState.value.startsSecret)
                    _uiState.update { it.copy(session = created, isStartingChat = false) }
                    send(content)
                } catch (e: Throwable) {
                    _uiState.update {
                        it.copy(
                            isStartingChat = false,
                            problem = ChatProblem.StartChat(unreachable = e is ServerOfflineException),
                        )
                    }
                }
            }
            return
        }

        send(content)
    }

    private fun send(content: String) {
        val currentSession = _uiState.value.session ?: return
        val lastAssistantId = _uiState.value.lastAssistantMessageId
        val tempMessageId = "temp-user-${currentSession.id}-${nextTempMessageNumber++}"
        val userMsg =
            ChatMessage(
                id = tempMessageId,
                sessionId = currentSession.id,
                role = MessageRole.USER,
                content = content,
                status = MessageStatus.SENDING,
            )

        // The message is on its way, so the composer lets go of it — and not a moment earlier.
        // The last answer's Undo goes with it: it belonged to that answer.
        _uiState.update {
            it.startingTurn().copy(
                messages = it.messages + userMsg,
                composerText = "",
                madeAutomatic = null,
            )
        }

        follow(
            turn =
                streamChatTurnUseCase(
                    sessionId = currentSession.id,
                    content = content,
                    afterAssistantMessageId = lastAssistantId,
                ),
            sessionId = currentSession.id,
            userMessageId = tempMessageId,
        )
    }

    /**
     * A conversation opened with its last question still unanswered — sent, then left before the
     * answer came, or the app closed.
     *
     * Leaving the screen stopped the listening, not the hub: if it is still writing, the answer is
     * followed from its first word, as if the screen had never been left. If it is not, and no
     * answer came, the turn died, and the screen says so and offers another go instead of showing
     * a question that looks like it is waiting on nothing.
     */
    private fun pickUpUnansweredQuestion(
        session: ConversationSession,
        messages: List<ChatMessage>,
    ) {
        if (messages.lastOrNull()?.role != MessageRole.USER) return

        if (!session.turnRunning) {
            _uiState.update { it.copy(turnState = TurnState.Failed) }
            return
        }

        _uiState.update { it.startingTurn().copy(turnState = TurnState.Reconnecting) }
        follow(
            turn =
                resumeTurnUseCase(
                    sessionId = session.id,
                    afterAssistantMessageId = _uiState.value.lastAssistantMessageId,
                ),
            sessionId = session.id,
            userMessageId = null,
            resuming = true,
        )
    }

    /**
     * The app is on screen again — unlocked, or back from another app.
     *
     * A turn left waiting (reconnecting, or past the wait and still working) was most likely
     * waiting on nothing but a phone that could not reach the hub. Now it can, so it asks at once
     * for the rest of the answer instead of sitting out the rest of a backoff; the words already
     * on screen stay, and the answer carries on after them.
     */
    fun onForeground() {
        // Cleared first: the follow below starts by saying it is reconnecting, which would stop it
        // at once if the app still counted as away.
        backgrounded = false
        val currentSession = _uiState.value.session ?: return
        if (!_uiState.value.turnState.isWaiting()) return

        follow(
            turn =
                resumeTurnUseCase(
                    sessionId = currentSession.id,
                    afterAssistantMessageId = _uiState.value.lastAssistantMessageId,
                ),
            sessionId = currentSession.id,
            userMessageId = followingUserMessageId,
            resuming = true,
        )
    }

    /**
     * The app has left the screen — locked, or another app in front.
     *
     * A turn left waiting (reconnecting, or still working) keeps asking the hub every 30 s while
     * the chat is open, so the answer lands without leaving it. Away from the screen nobody is
     * reading, so it stops asking and keeps the state; [onForeground] asks again at once. A turn
     * still streaming is left alone: the live stream costs nothing, and if it drops while the app
     * is away, [follow] stops it then.
     */
    fun onBackground() {
        backgrounded = true
        if (_uiState.value.turnState.isWaiting()) followJob?.cancel()
    }

    private fun TurnState.isWaiting() = this == TurnState.Reconnecting || this == TurnState.StillWorking

    /**
     * Asks for the answer again after the model failed to produce one.
     *
     * The question is already on the hub and stays where it is; only the answer is asked for
     * again, which is exactly what the screen promises.
     */
    private fun regenerate() {
        val currentSession = _uiState.value.session ?: return
        if (_uiState.value.turnState != TurnState.Failed) return

        // A Try again that can't get through leaves the answer as it was: still failed, for the
        // same reason, which is still true.
        reasonBeforeTryAgain = _uiState.value.failureReason
        _uiState.update { it.startingTurn() }

        follow(
            turn =
                regenerateAnswerUseCase(
                    sessionId = currentSession.id,
                    afterAssistantMessageId = _uiState.value.lastAssistantMessageId,
                ),
            sessionId = currentSession.id,
            userMessageId = null,
        )
    }

    /**
     * Follows a turn to whichever end it reaches, and puts the outcome where it belongs.
     *
     * The distinction the old version got wrong: a failure *before* the first word means the
     * question never arrived, so it is marked on the user's message and offered again. A failure
     * after it means the question is on the hub and being answered — so the partial text stays,
     * and the state goes on the turn rather than on a question that was never at fault.
     *
     * [userMessageId] is null when regenerating, because there is no new question to blame.
     *
     * [resuming] picks up a turn already under way: the question is known to have arrived, and the
     * words and parts on screen are where this one carries on from rather than starts over.
     */
    private fun follow(
        turn: Flow<ChatStreamEvent>,
        sessionId: String,
        userMessageId: String?,
        resuming: Boolean = false,
    ) {
        followJob?.cancel()
        followingUserMessageId = userMessageId
        val carriedText = if (resuming) _uiState.value.streamingMessage.orEmpty() else ""
        val carriedParts = if (resuming) _uiState.value.parts else emptyList()
        followJob =
            viewModelScope.launch {
                var accumulated = carriedText
                var delivered = resuming
                val answer = AnswerPartsBuilder(timeSource, carriedParts)

                turn
                    .catch { e ->
                        _uiState.update { it.copy(isWakingUp = false) }
                        if (delivered) {
                            // The question arrived; only the wait broke. Keep what was being read.
                            _uiState.update { it.copy(turnState = TurnState.Failed) }
                            return@catch
                        }
                        if (e is SecretLockedException) {
                            // The hub refused before taking the question: it was never sent.
                            holdLocked(userMessageId)
                            return@catch
                        }
                        if (e is ApprovalPendingException) {
                            // A card this phone had not seen yet, left by another: the message goes
                            // back in the composer, held the same way, and the chat is read again
                            // to show the card.
                            holdUnsent(userMessageId)
                            loadSession(sessionId)
                            return@catch
                        }
                        val failedStatus =
                            if (e is ServerOfflineException) {
                                MessageStatus.FAILED_OFFLINE
                            } else {
                                MessageStatus.FAILED_ERROR
                            }
                        // The bubble's "Not sent · Retry" says a question didn't go. A Try again that
                        // didn't go leaves the failed answer, and its Try again, where they were.
                        val tryingAgain = userMessageId == null
                        _uiState.update { state ->
                            state.copy(
                                streamingMessage = null,
                                turnState = if (tryingAgain) TurnState.Failed else TurnState.Idle,
                                failureReason = if (tryingAgain) reasonBeforeTryAgain else state.failureReason,
                                problem =
                                    if (tryingAgain) {
                                        ChatProblem.RetryAnswer(unreachable = e is ServerOfflineException)
                                    } else {
                                        state.problem
                                    },
                                messages =
                                    state.messages.map { msg ->
                                        if (msg.id == userMessageId) msg.copy(status = failedStatus) else msg
                                    },
                            )
                        }
                    }.collect { event ->
                        // The agent wakes up from the hub saying its model is loading until the hub
                        // says anything else: a thought, a word, a tool or the turn's end.
                        _uiState.update { it.copy(isWakingUp = event is ChatStreamEvent.ModelLoading) }
                        when (event) {
                            // The hub has the question. The receipt says so now rather than when the
                            // answer lands, which on a cold model can be a minute away.
                            is ChatStreamEvent.Accepted -> {
                                delivered = true
                                _uiState.update { state ->
                                    state.copy(
                                        messages =
                                            state.messages.map { msg ->
                                                if (msg.id ==
                                                    userMessageId
                                                ) {
                                                    msg.copy(status = MessageStatus.SENT)
                                                } else {
                                                    msg
                                                }
                                            },
                                    )
                                }
                            }

                            is ChatStreamEvent.Reasoning -> {
                                answer.thinking()
                                _uiState.update { it.copy(isThinking = true) }
                            }

                            // The agent offering Secret Mode is a silent step: nothing is shown running.
                            is ChatStreamEvent.ToolExecuting -> {
                                answer.stopThinking()
                                _uiState.update {
                                    it.copy(
                                        activeTool = event.tool.takeUnless { tool ->
                                            tool == HubTool.OFFER_SECRET_MODE
                                        },
                                        activeToolAction = event.action,
                                        isThinking = false,
                                        parts = answer.parts(),
                                    )
                                }
                            }

                            is ChatStreamEvent.ToolResult -> {
                                answer.tool(event.tool, event.success, event.summary, event.automatic)
                                _uiState.update {
                                    it.copy(activeTool = null, activeToolAction = null, parts = answer.parts())
                                }
                            }

                            is ChatStreamEvent.Delta -> {
                                delivered = true
                                accumulated += event.content
                                answer.text(event.content)
                                _uiState.update {
                                    it.copy(
                                        streamingMessage = accumulated,
                                        turnState = TurnState.Streaming,
                                        isThinking = false,
                                        parts = answer.parts(),
                                    )
                                }
                            }

                            // The hub took back words that claimed what no tool did (backend #5): the
                            // answer goes back to what came before them, and the new words follow.
                            is ChatStreamEvent.Retract -> {
                                answer.reset(event.parts)
                                accumulated =
                                    event.parts.filterIsInstance<AnswerPart.Text>().joinToString("") { it.content }
                                _uiState.update { it.copy(streamingMessage = accumulated, parts = answer.parts()) }
                            }

                            is ChatStreamEvent.ToolApprovalProposal -> {
                                answer.proposal(event)
                                _uiState.update { it.copy(isThinking = false, parts = answer.parts()) }
                            }

                            is ChatStreamEvent.ToolDeclined -> {
                                answer.declined(event.tool, event.summary)
                                _uiState.update { it.copy(parts = answer.parts()) }
                            }

                            // Paused on its cards: the answer so far is saved, and put where a
                            // finished one goes, with the cards in it.
                            is ChatStreamEvent.AwaitingApproval -> {
                                answer.stopThinking()
                                val paused =
                                    ChatMessage(
                                        id = event.messageId,
                                        sessionId = sessionId,
                                        role = MessageRole.ASSISTANT,
                                        content = event.assistantContent,
                                        status = MessageStatus.SENT,
                                        parts = event.parts.ifEmpty { answer.parts() },
                                    )
                                _uiState.update { state ->
                                    state.endingTurn(userMessageId, paused).copy(turnState = TurnState.AwaitingApproval)
                                }
                            }

                            is ChatStreamEvent.Done -> {
                                answer.stopThinking()
                                val assistantMsg =
                                    ChatMessage(
                                        id = event.messageId,
                                        sessionId = sessionId,
                                        role = MessageRole.ASSISTANT,
                                        content = event.assistantContent,
                                        status = MessageStatus.SENT,
                                        // The hub's record wins: it saw the whole turn, where this
                                        // phone may have joined it part way. An older hub sends
                                        // none, and what was watched here is the next best thing.
                                        parts = event.parts.ifEmpty { answer.parts() },
                                    )
                                _uiState.update { state ->
                                    state.endingTurn(userMessageId, assistantMsg).keptPrivate(event, assistantMsg.parts)
                                }
                            }

                            // The stream is gone but the hub has not finished; the words so far stay.
                            is ChatStreamEvent.Reconnecting -> {
                                _uiState.update { it.copy(turnState = TurnState.Reconnecting) }
                                // Dropped while the app is away: stop asking until it comes back.
                                if (backgrounded) this@launch.cancel()
                            }

                            is ChatStreamEvent.StillWorking -> {
                                _uiState.update { it.copy(turnState = TurnState.StillWorking) }
                                if (backgrounded) this@launch.cancel()
                            }

                            is ChatStreamEvent.TurnFailed -> {
                                answer.stopThinking()
                                _uiState.update {
                                    it.copy(
                                        turnState = TurnState.Failed,
                                        failureReason = event.reason,
                                        isThinking = false,
                                        activeTool = null,
                                        activeToolAction = null,
                                        parts = answer.parts(),
                                    )
                                }
                            }

                            else -> {}
                        }
                    }
            }
    }

    /**
     * The member's answer to one card.
     *
     * The paused answer leaves the transcript and becomes the answer being written again, with the
     * card marked, so what follows - the write running, the model going on - lands after it exactly
     * as a live turn would. While other cards of its step still wait the hub only records this one
     * and the turn pauses again; after the last it carries on to its end, as the same message.
     */
    private fun decide(
        toolCallId: String,
        approved: Boolean,
        edited: ProposalDetails? = null,
    ) {
        val state = _uiState.value
        val currentSession = state.session ?: return
        if (state.turnState != TurnState.AwaitingApproval) return
        val paused = state.messages.lastOrNull { it.role == MessageRole.ASSISTANT } ?: return
        if (state.pendingProposals.none { it.toolCallId == toolCallId }) return

        val decided = if (approved) ProposalStatus.Approved else ProposalStatus.Declined
        val parts =
            paused.parts.map { part ->
                if (part is AnswerPart.Proposal && part.toolCallId == toolCallId) {
                    // Approved with changes: the card shows what the member changed it to.
                    val details = if (approved && edited != null) part.details.withEdit(edited) else part.details
                    part.copy(status = decided, details = details)
                } else {
                    part
                }
            }
        _uiState.update {
            it.startingTurn().copy(
                messages = it.messages.filterNot { msg -> msg.id == paused.id },
                streamingMessage = paused.content,
                parts = parts,
                holdingForCard = false,
            )
        }

        follow(
            turn = decideToolProposalUseCase(currentSession.id, toolCallId, approved, edited),
            sessionId = currentSession.id,
            userMessageId = null,
            resuming = true,
        )
    }

    /**
     * Approve, with the card's "from now on" box ticked: the write is made automatic first, so the
     * hub already knows when the turn carries on, and any more of the same in this answer run
     * without a card. If the setting can't be saved, this card is still approved; the next one asks.
     * [edited] is what the member changed on the card, sent as [decide] sends it.
     */
    private fun approveAutomatically(
        toolCallId: String,
        edited: ProposalDetails? = null,
    ) {
        val card = _uiState.value.pendingProposals.firstOrNull { it.toolCallId == toolCallId } ?: return
        val action = card.action
        if (action == null || alwaysAsks(action)) {
            decide(toolCallId, approved = true, edited = edited)
            return
        }
        viewModelScope.launch {
            val saved = runCatchingSafe { setToolApprovalUseCase(card.tool, action, automatic = true) }.isSuccess
            if (saved) _uiState.update { it.copy(madeAutomatic = AutomaticWrite(card.tool, action)) }
            decide(toolCallId, approved = true, edited = edited)
        }
    }

    /** Undo on "Adding events is now automatic": the next one asks again. */
    private fun undoAutomatic() {
        val made = _uiState.value.madeAutomatic ?: return
        viewModelScope.launch {
            runCatchingSafe { setToolApprovalUseCase(made.tool, made.action, automatic = false) }
                .onSuccess { _uiState.update { it.copy(madeAutomatic = null) } }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            problem = ChatProblem.UndoAutomatic(unreachable = e is ServerOfflineException),
                        )
                    }
                }
        }
    }

    /**
     * The hub refused a send as locked: it let go an unlock the phone still held, so the check in
     * [sendMessage] let it through. What they wrote goes back to the composer, unsent, and the pad
     * is asked for.
     */
    private fun holdLocked(userMessageId: String?) {
        _uiState.update { state ->
            val unsent = state.messages.firstOrNull { it.id == userMessageId }
            state.copy(
                messages = state.messages.filterNot { it.id == userMessageId },
                composerText = unsent?.content ?: state.composerText,
                streamingMessage = null,
                turnState = TurnState.Idle,
                parts = emptyList(),
                askingForPinToSend = true,
            )
        }
    }

    /** A message the hub would not take while a card waits: back in the composer, and held. */
    private fun holdUnsent(userMessageId: String?) {
        _uiState.update { state ->
            val unsent = state.messages.firstOrNull { it.id == userMessageId }
            state.copy(
                messages = state.messages.filterNot { it.id == userMessageId },
                composerText = unsent?.content ?: state.composerText,
                streamingMessage = null,
                turnState = TurnState.AwaitingApproval,
                holdingForCard = true,
                parts = emptyList(),
            )
        }
    }

    private companion object {
        /** The seeded Home & Life Coordinator, which every new chat starts with. */
        const val BUILT_IN_AGENT_SLUG = "assistant"
    }

    /** The ON pill: Secret Mode turns off after the sheet, or at once for a member who said not to ask. */
    private fun secretPillTapped() {
        // The chat is being made with the setting of the first tap.
        if (_uiState.value.isStartingChat) return
        // Nothing has been said in a new chat yet, so there is nothing to ask about.
        if (_uiState.value.session == null) {
            _uiState.update { it.copy(startsSecret = false, secretParts = emptyList()) }
            return
        }
        viewModelScope.launch {
            // A phone that cannot tell asks: the sheet is the safe side.
            if (runCatchingSafe { asksBeforeSecretOff() }.getOrDefault(true)) {
                _uiState.update { it.copy(askingToTurnOffSecret = true) }
            } else {
                toggleSecret(false)
            }
        }
    }

    /** "Keep secret" on the sheet, or the sheet dismissed: nothing changes. */
    private fun keepSecret() {
        _uiState.update { it.copy(askingToTurnOffSecret = false) }
    }

    /** "Turn off" on the sheet, with its "Don't ask again" box. */
    private fun turnOffSecret(dontAskAgain: Boolean) {
        _uiState.update { it.copy(askingToTurnOffSecret = false) }
        if (dontAskAgain) viewModelScope.launch { runCatchingSafe { stopAskingBeforeSecretOff() } }
        toggleSecret(false)
    }

    private fun toggleSecret(isSecret: Boolean) {
        // The chat is being made with the setting of the first tap.
        if (_uiState.value.isStartingChat) return
        val currentSession = _uiState.value.session
        if (currentSession == null) {
            // A new chat isn't on the hub yet: it is created secret with the first message.
            _uiState.update {
                it.copy(
                    startsSecret = isSecret,
                    secretParts = if (isSecret) listOf(SecretPart(from = 0)) else emptyList(),
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                val updated = toggleSecretModeUseCase(currentSession.id, isSecret)
                _uiState.update {
                    it.copy(
                        session = updated,
                        secretParts =
                            if (updated.isSecret) {
                                it.secretParts.turnedOn(at = it.messages.size)
                            } else {
                                it.secretParts.turnedOff(at = it.messages.size)
                            },
                        // Secret now, so there is nothing left to offer.
                        secretOffer = if (updated.isSecret) null else it.secretOffer,
                    )
                }
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(
                        problem = ChatProblem.ToggleSecret(unreachable = e is ServerOfflineException),
                    )
                }
            }
        }
    }

    /** "Make it secret" on the offer card: the same as the OFF pill, from after the answer. */
    private fun acceptSecretOffer() {
        onMemberInput()
        toggleSecret(true)
    }

    /**
     * "Not now" on the offer card. The card goes at once; the hub is told so the agent stops
     * offering in this chat, and the offer comes back only on the next message it judges private.
     * A failed decline costs no more than the agent offering again, so it isn't put to the member.
     */
    private fun declineSecretOffer() {
        onMemberInput()
        val currentSession = _uiState.value.session ?: return
        _uiState.update { it.copy(secretOffer = null) }
        viewModelScope.launch { runCatchingSafe { declineSecretOfferUseCase(currentSession.id) } }
    }
}

/**
 * A turn the hub kept private, in a chat that isn't secret: its question is marked so, and the
 * chat offers to go secret when the hub suggests it. In a secret chat every message is private
 * already, and saying so under each would be noise.
 */
private fun ChatSessionUiState.keptPrivate(
    done: ChatStreamEvent.Done,
    parts: List<AnswerPart>,
): ChatSessionUiState {
    if (session?.isSecret == true) return this
    val question = messages.indexOfLast { it.role == MessageRole.USER }
    val marked =
        if (done.isTurnSecret && question >= 0) {
            messages.toMutableList().also { it[question] = it[question].copy(isPrivate = true) }
        } else {
            messages
        }
    val offer =
        when {
            !done.suggestSecretMode -> null
            parts.any { it is AnswerPart.ToolDone && it.tool == HubTool.OFFER_SECRET_MODE } -> SecretOffer.Agent
            else -> SecretOffer.Judged
        }
    return copy(messages = marked, secretOffer = offer)
}

/**
 * The chat's secret stretches, read off each message's own flag: the hub keeps secrecy per message,
 * so a chat reopened finds its markers where they were. A chat secret now has a last part running
 * on, from its last stretch or, with nothing said since it turned, from the end.
 */
internal fun secretParts(
    messages: List<ChatMessage>,
    secretNow: Boolean,
): List<SecretPart> {
    val parts = mutableListOf<SecretPart>()
    var from: Int? = null
    messages.forEachIndexed { index, message ->
        val start = from
        if (message.isSecret && start == null) from = index
        if (!message.isSecret && start != null) {
            parts += SecretPart(start, until = index)
            from = null
        }
    }
    val open = from
    when {
        secretNow -> parts += SecretPart(open ?: messages.size)
        open != null -> parts += SecretPart(open, until = messages.size)
    }
    return parts
}

/** Everything in the chat is secret and held back: there is nothing to show but the locked screen. */
private fun allWithheld(messages: List<ChatMessage>): Boolean = messages.isNotEmpty() && messages.all { it.withheld }

/** Secret from after the message at [at] on. */
private fun List<SecretPart>.turnedOn(at: Int): List<SecretPart> =
    if (isNotEmpty() && last().until == null) this else this + SecretPart(at)

/** The running part ends at [at]; one with nothing said in it leaves no part at all. */
private fun List<SecretPart>.turnedOff(at: Int): List<SecretPart> {
    val running = lastOrNull()?.takeIf { it.until == null } ?: return this
    return dropLast(1) + listOfNotNull(running.copy(until = at).takeIf { at > running.from })
}

/**
 * A turn that has ended, in the transcript: its question marked sent, and its answer in place of
 * an earlier copy of itself - an answer that paused on a card carries on as the same message.
 */
private fun ChatSessionUiState.endingTurn(
    userMessageId: String?,
    answer: ChatMessage,
) = copy(
    streamingMessage = null,
    turnState = TurnState.Idle,
    messages =
        messages
            .filterNot { it.id == answer.id }
            .map { msg -> if (msg.id == userMessageId) msg.copy(status = MessageStatus.SENT) else msg } + answer,
    isThinking = false,
    activeTool = null,
    activeToolAction = null,
    parts = emptyList(),
)

/** A new turn: nothing is carried over from the last one's thinking, tools, failure or offer. */
private fun ChatSessionUiState.startingTurn() =
    copy(
        streamingMessage = "",
        turnState = TurnState.Streaming,
        failureReason = null,
        problem = null,
        secretOffer = null,
        isThinking = false,
        isWakingUp = false,
        activeTool = null,
        activeToolAction = null,
        parts = emptyList(),
    )

/**
 * An answer's parts, built as its events arrive: each stretch of text, each stretch of thinking,
 * and each tool, in the order they happened.
 *
 * Thinking is timed from the first thought of a stretch to whatever ends it: a word, a tool, the
 * end of the turn. A tool's own running time is not thinking. [carried] is what a resumed turn
 * already showed, which it carries on from rather than starts over.
 */
private class AnswerPartsBuilder(
    private val timeSource: TimeSource,
    carried: List<AnswerPart>,
) {
    private val parts = carried.toMutableList()
    private var thinkingSince: TimeMark? = null

    fun parts(): List<AnswerPart> = parts.toList()

    /** Back to [kept], what the hub kept when it took back the words after them. */
    fun reset(kept: List<AnswerPart>) {
        thinkingSince = null
        parts.clear()
        parts += kept
    }

    fun thinking() {
        if (thinkingSince == null) thinkingSince = timeSource.markNow()
    }

    fun stopThinking() {
        val since = thinkingSince ?: return
        thinkingSince = null
        parts += AnswerPart.Thought(since.elapsedNow().toShownSeconds())
    }

    fun text(content: String) {
        stopThinking()
        val last = parts.lastOrNull()
        if (last is AnswerPart.Text) {
            parts[parts.lastIndex] = last.copy(content = last.content + content)
        } else {
            parts += AnswerPart.Text(content)
        }
    }

    /**
     * A write that was approved runs where its card was, the way the hub saves it; any other tool
     * is a new step at the end.
     */
    fun tool(
        name: String,
        succeeded: Boolean,
        summary: ToolSummary? = null,
        automatic: Boolean = false,
    ) {
        stopThinking()
        val step =
            if (succeeded) AnswerPart.ToolDone(name, summary, automatic) else AnswerPart.ToolFailed(name, summary)
        val card = decidedCard(name, ProposalStatus.Approved)
        if (card >= 0) parts[card] = step else parts += step
    }

    fun proposal(event: ChatStreamEvent.ToolApprovalProposal) {
        stopThinking()
        parts += AnswerPart.Proposal(event.toolCallId, event.tool, event.action, event.details)
    }

    fun declined(
        name: String,
        summary: ToolSummary?,
    ) {
        val step = AnswerPart.Declined(name, summary)
        val card = decidedCard(name, ProposalStatus.Declined)
        if (card >= 0) parts[card] = step else parts += step
    }

    /** The first card of [tool] answered with [status] that has not become a step yet, or -1. */
    private fun decidedCard(
        tool: String,
        status: ProposalStatus,
    ): Int = parts.indexOfFirst { it is AnswerPart.Proposal && it.tool == tool && it.status == status }
}

/** Whole seconds, and never zero: a turn that thought at all thought for "1 s", not "0 s". */
private fun Duration.toShownSeconds(): Int = maxOf(1L, (inWholeMilliseconds / 1000.0).roundToLong()).toInt()
