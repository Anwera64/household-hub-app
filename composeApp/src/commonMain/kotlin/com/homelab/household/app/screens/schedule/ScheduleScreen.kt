package com.homelab.household.app.screens.schedule

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.ResultEffect
import com.homelab.household.app.components.editEventMessage
import com.homelab.household.app.navigation.CalendarConnected
import com.homelab.household.app.util.ObserveEvents
import com.homelab.household.presentation.schedule.ScheduleEvent
import com.homelab.household.presentation.schedule.ScheduleViewModel
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

/** What the household has on, a week at a time from today. */
@Composable
fun ScheduleScreen(
    onProfile: () -> Unit,
    onConnectCalendar: () -> Unit,
    onEditEvent: (firstMessage: String) -> Unit,
    tabs: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ScheduleViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()

    // Back from connecting a calendar, from the card here or from Profile: its events belong here now.
    ResultEffect<CalendarConnected> { viewModel.refresh() }

    // Back from the chat Edit opened, by either way out of it: the event may have moved or gone.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }

    ObserveEvents(viewModel.events) { event ->
        when (event) {
            ScheduleEvent.Profile -> onProfile()
            ScheduleEvent.ConnectCalendar -> onConnectCalendar()
            is ScheduleEvent.EditInChat -> scope.launch { onEditEvent(editEventMessage(event.title, event.start)) }
        }
    }

    ScheduleContent(state = state, onAction = viewModel::onAction, tabs = tabs, modifier = modifier)
}
