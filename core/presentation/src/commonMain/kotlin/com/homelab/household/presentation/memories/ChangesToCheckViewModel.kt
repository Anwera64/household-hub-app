package com.homelab.household.presentation.memories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homelab.household.domain.exception.ServerOfflineException
import com.homelab.household.domain.model.DeviceTimeZone
import com.homelab.household.domain.usecase.AnswerChangeUseCase
import com.homelab.household.domain.usecase.AnswerHeldFactUseCase
import com.homelab.household.domain.usecase.GetChangesToCheckUseCase
import com.homelab.household.domain.usecase.UndoChangeAnswerUseCase
import com.homelab.household.domain.usecase.UndoHeldFactAnswerUseCase
import com.homelab.household.domain.util.runCatchingSafe
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Changes to check, opened from the memory page's band. Each answer, to a change or to a fact not
 * saved yet, saves in place and leaves a done row with Undo, which lasts until the page is left.
 */
@OptIn(ExperimentalTime::class)
class ChangesToCheckViewModel(
    private val getChangesToCheck: GetChangesToCheckUseCase,
    answerChange: AnswerChangeUseCase,
    undoChangeAnswer: UndoChangeAnswerUseCase,
    answerHeldFact: AnswerHeldFactUseCase,
    undoHeldFactAnswer: UndoHeldFactAnswerUseCase,
    private val deviceTimeZone: DeviceTimeZone,
    private val clock: Clock = Clock.System,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChangesToCheckUiState())
    val uiState: StateFlow<ChangesToCheckUiState> = _uiState.asStateFlow()

    private val _events = Channel<ChangesToCheckEvent>(Channel.BUFFERED)

    /** The way out of the page, once. */
    val events: Flow<ChangesToCheckEvent> = _events.receiveAsFlow()

    private val answers =
        ChangeAnswers(
            scope = viewModelScope,
            answerChange = answerChange,
            undoChangeAnswer = undoChangeAnswer,
            rows = { _uiState.value.toCheck },
            update = { change -> _uiState.update { it.copy(toCheck = change(it.toCheck)) } },
        )

    private val heldAnswers =
        HeldAnswers(
            scope = viewModelScope,
            answerHeldFact = answerHeldFact,
            undoHeldFactAnswer = undoHeldFactAnswer,
            rows = { _uiState.value.held },
            update = { change -> _uiState.update { it.copy(held = change(it.held)) } },
            onGone = ::load,
        )

    init {
        load()
    }

    /** Also the "Try again" when the hub didn't answer. */
    private fun load() {
        _uiState.update { it.copy(status = MemoriesStatus.Loading) }
        viewModelScope.launch {
            runCatchingSafe { getChangesToCheck() }.fold(
                onSuccess = { changes ->
                    _uiState.update {
                        it.copy(
                            status = MemoriesStatus.Ready,
                            toCheck = changes.toCheck.map { card -> changeRowOf(card, deviceTimeZone, clock) },
                            waiting = changes.waiting.map { card -> changeRowOf(card, deviceTimeZone, clock) },
                            held = changes.held.map { fact -> heldRowOf(fact, deviceTimeZone, clock) },
                        )
                    }
                },
                onFailure = { error ->
                    val status =
                        if (error is ServerOfflineException) MemoriesStatus.Unreachable else MemoriesStatus.Failed
                    _uiState.update { it.copy(status = status) }
                },
            )
        }
    }

    /** Everything the member does on the page. */
    fun onAction(action: ChangesToCheckAction) {
        when (action) {
            ChangesToCheckAction.Back -> _events.trySend(ChangesToCheckEvent.Back)
            is ChangesToCheckAction.Answer -> answers.answer(action.changeId, action.answer)
            is ChangesToCheckAction.Undo -> answers.undo(action.changeId)
            ChangesToCheckAction.Retry -> load()
            is ChangesToCheckAction.HeldAnswer -> heldAnswers.answer(action.heldId, action.answer)
            is ChangesToCheckAction.HeldUndo -> heldAnswers.undo(action.heldId)
        }
    }
}
