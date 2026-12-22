package com.homelab.household.app.screens.schedule

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.ResultEffect
import com.homelab.household.app.navigation.CalendarConnected
import com.homelab.household.app.util.ObserveEvents
import com.homelab.household.presentation.schedule.ScheduleEvent
import com.homelab.household.presentation.schedule.ScheduleViewModel
import org.koin.compose.viewmodel.koinViewModel

/** What the household has on, a week at a time from today. */
@Composable
fun ScheduleScreen(
    onProfile: () -> Unit,
    onConnectCalendar: () -> Unit,
    tabs: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ScheduleViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Back from connecting a calendar, from the card here or from Profile: its events belong here now.
    ResultEffect<CalendarConnected> { viewModel.refresh() }

    ObserveEvents(viewModel.events) { event ->
        when (event) {
            ScheduleEvent.Profile -> onProfile()
            ScheduleEvent.ConnectCalendar -> onConnectCalendar()
        }
    }

    ScheduleContent(state = state, onAction = viewModel::onAction, tabs = tabs, modifier = modifier)
}
