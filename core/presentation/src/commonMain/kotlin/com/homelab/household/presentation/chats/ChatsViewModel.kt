package com.homelab.household.presentation.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homelab.household.domain.model.ConversationSession
import com.homelab.household.domain.model.DeviceTimeZone
import com.homelab.household.domain.usecase.ListSessionsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * The Chats tab: the conversations, and the search that runs over them.
 *
 * Search is on-device for the MVP. The list the hub returns is already the whole list, so
 * filtering it here costs nothing, works offline over whatever is loaded, and needed no backend
 * work at all — which is why the screen's footnote says plainly what it cannot do, so a miss is
 * not mistaken for a lost chat. Full-text search comes after the MVP.
 */
@OptIn(ExperimentalTime::class)
class ChatsViewModel(
    private val listSessionsUseCase: ListSessionsUseCase,
    /** Throws away every unlock on this phone: the bar's Lock now. */
    private val lockSecretChats: () -> Unit = {},
    /** Each time secret chats lock again: Lock now, idle, the app leaving the screen, signing out. */
    secretLocks: Flow<Unit> = emptyFlow(),
    private val deviceTimeZone: DeviceTimeZone = DeviceTimeZone { 0 },
    private val clock: Clock = Clock.System,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChatsUiState())
    val uiState: StateFlow<ChatsUiState> = _uiState.asStateFlow()

    private val _events = Channel<ChatsEvent>(Channel.BUFFERED)

    /** The ways out of the list, once each. */
    val events: Flow<ChatsEvent> = _events.receiveAsFlow()

    private var all: List<ConversationSession> = emptyList()

    init {
        viewModelScope.launch {
            secretLocks.collect {
                holdBackSecretTitles()
                load()
            }
        }
    }

    /** Everything the member does on the screen. */
    fun onAction(action: ChatsAction) {
        when (action) {
            is ChatsAction.Search -> search(action.query)
            ChatsAction.CancelSearch -> search("")
            is ChatsAction.Open -> leave(ChatsEvent.Open(action.sessionId))
            ChatsAction.NewChat -> leave(ChatsEvent.NewChat)
            ChatsAction.Retry -> load()
            ChatsAction.UnlockSecretChats -> leave(ChatsEvent.UnlockSecretChats)
            ChatsAction.LockNow -> lockSecretChats()
        }
    }

    private fun leave(event: ChatsEvent) {
        _events.trySend(event)
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                all = listSessionsUseCase()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loaded = true,
                        total = all.size,
                        visible = matching(it.query),
                        ages = agesOf(all),
                    )
                }
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load chats")
                }
            }
        }
    }

    private fun search(query: String) {
        _uiState.update { it.copy(query = query, visible = matching(query)) }
    }

    private fun agesOf(sessions: List<ConversationSession>): Map<String, ChatAge> {
        val now = clock.now()
        val offset = deviceTimeZone.offsetSecondsAt(now)
        return sessions
            .mapNotNull { session -> session.updatedAt?.let { session.id to chatAge(it, now, offset) } }
            .toMap()
    }

    /**
     * The titles on screen came with an unlock that is gone. They go at once, before the hub is
     * asked again, so a hub that cannot be reached does not leave them showing.
     */
    private fun holdBackSecretTitles() {
        all =
            all.map { session ->
                if (session.isSecret || session.hasSecretPart) {
                    session.copy(title = "", lastMessagePreview = null, isLocked = true)
                } else {
                    session
                }
            }
        _uiState.update { it.copy(visible = matching(it.query)) }
    }

    /**
     * Secret chats are never a search result, locked or not, and nor is a chat that holds a secret
     * part — a title you can find is a title you have read. Off a blank query the list is whole,
     * secret rows included, because that is the list itself rather than a search of it.
     */
    private fun matching(query: String): List<ConversationSession> {
        if (query.isBlank()) return all
        return all.filter { session ->
            !session.isSecret && !session.hasSecretPart &&
                (
                    session.title.contains(query, ignoreCase = true) ||
                        session.agentName?.contains(query, ignoreCase = true) == true
                )
        }
    }
}
