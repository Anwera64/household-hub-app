package com.homelab.household.presentation.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homelab.household.domain.exception.ServerOfflineException
import com.homelab.household.domain.model.DeviceTimeZone
import com.homelab.household.domain.model.EventDate
import com.homelab.household.domain.model.HouseholdEvents
import com.homelab.household.domain.usecase.GetCalendarUseCase
import com.homelab.household.domain.usecase.GetCurrentUserUseCase
import com.homelab.household.domain.usecase.GetHouseholdWeekUseCase
import com.homelab.household.domain.usecase.ListHouseholdMembersUseCase
import com.homelab.household.domain.util.runCatchingSafe
import com.homelab.household.presentation.eventdetails.EventDetailsMapper
import com.homelab.household.presentation.household.noneReadable
import com.homelab.household.presentation.household.toPerson
import com.homelab.household.presentation.household.unreadCalendars
import com.homelab.household.presentation.memories.civil
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** The household's week from today, and each week after it as the end of the list is reached. */
@OptIn(ExperimentalTime::class)
class ScheduleViewModel(
    private val getHouseholdWeek: GetHouseholdWeekUseCase,
    private val listHouseholdMembers: ListHouseholdMembersUseCase,
    private val getCurrentUser: GetCurrentUserUseCase,
    private val getCalendar: GetCalendarUseCase,
    private val deviceTimeZone: DeviceTimeZone,
    private val clock: Clock = Clock.System,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ScheduleUiState())
    val uiState: StateFlow<ScheduleUiState> = _uiState.asStateFlow()

    private val _events = Channel<ScheduleEvent>(Channel.BUFFERED)

    /** The ways out of Schedule, once each. */
    val events: Flow<ScheduleEvent> = _events.receiveAsFlow()

    /** Every week the hub has answered with, from today's on. */
    private var answers: List<HouseholdEvents> = emptyList()
    private var today: Long = 0
    private var loading: Job? = null
    private var readingAgain: Job? = null

    /** Which event's details are open, to find it again in newer answers. */
    private var opened: ScheduleAction.OpenEvent? = null

    /** Edit opened a chat, which may have changed what is on by the time the member is back. */
    private var leftForChat = false

    init {
        refresh()
    }

    fun onAction(action: ScheduleAction) {
        when (action) {
            is ScheduleAction.ChooseMember -> choose(action.memberId)
            ScheduleAction.LoadNextWeek -> loadNextWeek()
            ScheduleAction.ToggleUnreadable -> _uiState.update { it.copy(namesUnread = !it.namesUnread) }
            ScheduleAction.Retry -> refresh()
            is ScheduleAction.OpenEvent -> openEvent(action)
            ScheduleAction.EditEvent -> editEvent()
            ScheduleAction.CloseEvent -> closeEvent()
            ScheduleAction.ConnectCalendar -> _events.trySend(ScheduleEvent.ConnectCalendar)
            ScheduleAction.OpenProfile -> _events.trySend(ScheduleEvent.Profile)
        }
    }

    /** From today again, dropping the weeks shown: after Try again, or once a calendar is connected. */
    fun refresh() {
        loading?.cancel()
        readingAgain?.cancel()
        answers = emptyList()
        today = dayOnThePhone()
        _uiState.update {
            it.copy(
                status = ScheduleStatus.Loading,
                offersToConnect = false,
                unread = null,
                namesUnread = false,
                sharesNothing = false,
                weeks = emptyList(),
                nextWeek = NextWeek.Waiting,
                arriving = listOf(today, today + 1).map(weeksOf(it)::headingOf),
            )
        }
        loading =
            viewModelScope.launch {
                runCatchingSafe {
                    val you = getCurrentUser()
                    _uiState.update { it.copy(you = you?.toPerson(you)) }
                    val people = listHouseholdMembers().map { it.toPerson(you) }
                    _uiState.update { state ->
                        state.copy(people = people, chosen = people.firstOrNull { it.id == state.chosen?.id })
                    }
                    val connected = hasCalendar()
                    connected to getHouseholdWeek(EventDate.fromEpochDay(today))
                }.fold(
                    onSuccess = { (connected, firstWeek) ->
                        answers = listOf(firstWeek)
                        val status = if (firstWeek.noneReadable) ScheduleStatus.NoneReadable else ScheduleStatus.Ready
                        _uiState.update { shown(it.copy(status = status, offersToConnect = !connected)) }
                    },
                    onFailure = { error -> _uiState.update { it.copy(status = failure(error)) } },
                )
            }
    }

    /** Schedule is in front of the member again. Only back from the chat Edit opened is there more to read. */
    fun onResumed() {
        if (!leftForChat) return
        leftForChat = false
        if (_uiState.value.status == ScheduleStatus.Ready && today == dayOnThePhone()) readAgain() else refresh()
    }

    /** The weeks on screen again, which stay as they are until all of them have answered. */
    private fun readAgain() {
        readingAgain?.cancel()
        val firstDays = weeksOf(_uiState.value).let { weeks -> answers.indices.map(weeks::firstDayOf) }
        readingAgain =
            viewModelScope.launch {
                runCatchingSafe {
                    coroutineScope {
                        firstDays.map { day -> async { getHouseholdWeek(EventDate.fromEpochDay(day)) } }.awaitAll()
                    }
                }.fold(
                    onSuccess = { newer ->
                        // The next week may have arrived below them meanwhile.
                        answers = newer + answers.drop(newer.size)
                        if (newer.first().noneReadable) {
                            closeEvent()
                            _uiState.update {
                                it.copy(status = ScheduleStatus.NoneReadable, unread = null, weeks = emptyList())
                            }
                        } else {
                            _uiState.update { shown(it) }
                            opened?.let(::openEvent)
                        }
                    },
                    // What was on screen may no longer be so, and nothing would say it.
                    onFailure = { error ->
                        closeEvent()
                        _uiState.update { it.copy(status = failure(error)) }
                    },
                )
            }
    }

    private fun failure(error: Throwable) =
        if (error is ServerOfflineException) ScheduleStatus.Unreachable else ScheduleStatus.Failed

    private fun dayOnThePhone(): Long {
        val now = clock.now()
        return civil(now, deviceTimeZone.offsetSecondsAt(now)).epochDay
    }

    /** Not knowing whether one is connected is no reason to offer it, nor to keep the week back. */
    private suspend fun hasCalendar(): Boolean =
        runCatchingSafe { getCalendar() != null }
            .getOrElse { error -> if (error is ServerOfflineException) throw error else true }

    private fun choose(memberId: String?) =
        _uiState.update { state -> shown(state.copy(chosen = state.people.firstOrNull { it.id == memberId })) }

    /** The details of the event [tapped], or none if it is no longer there. */
    private fun openEvent(tapped: ScheduleAction.OpenEvent) {
        val event =
            answers
                .flatMap { it.events }
                .firstOrNull { it.id == tapped.id && it.occurrenceStart == tapped.occurrenceStart }
                ?: return closeEvent()
        opened = tapped
        _uiState.update { it.copy(openEvent = EventDetailsMapper(it.people, deviceTimeZone).toDetails(event)) }
    }

    private fun closeEvent() {
        opened = null
        _uiState.update { it.copy(openEvent = null) }
    }

    /** The details close first, so Back from the chat finds Schedule without them. */
    private fun editEvent() {
        val event = _uiState.value.openEvent ?: return
        closeEvent()
        leftForChat = true
        _events.trySend(ScheduleEvent.EditInChat(title = event.title, start = event.start))
    }

    private fun loadNextWeek() {
        val state = _uiState.value
        if (state.status != ScheduleStatus.Ready || state.nextWeek is NextWeek.Loading) return
        val weeks = weeksOf(state)
        val firstDay = weeks.firstDayOf(answers.size)
        _uiState.update { it.copy(nextWeek = NextWeek.Loading(weeks.headingOf(firstDay))) }
        loading =
            viewModelScope.launch {
                runCatchingSafe { getHouseholdWeek(EventDate.fromEpochDay(firstDay)) }.fold(
                    onSuccess = { week ->
                        answers = answers + week
                        _uiState.update { shown(it.copy(nextWeek = NextWeek.Waiting)) }
                    },
                    onFailure = {
                        _uiState.update { it.copy(nextWeek = NextWeek.Failed(after = weeks.dateOf(firstDay - 1))) }
                    },
                )
            }
    }

    /** [state] with the weeks loaded so far, as its chosen chip shows them. */
    private fun shown(state: ScheduleUiState): ScheduleUiState {
        if (state.status != ScheduleStatus.Ready) return state
        val weeks = weeksOf(state)
        val chosen = state.chosen
        return state.copy(
            unread = unreadCalendars(answers, state.people),
            // Your own events are yours whether or not you share them, so this is only ever said of others.
            sharesNothing =
                chosen != null &&
                    !chosen.isYou &&
                    answers.last().members.any { it.memberId == chosen.id && it.calendars == 0 },
            weeks = answers.mapIndexed { position, answer -> weeks.week(position, answer.events, chosen) },
        )
    }

    private fun weeksOf(state: ScheduleUiState) = ScheduleWeeks(today, state.people, deviceTimeZone)
}
