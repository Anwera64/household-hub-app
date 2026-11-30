package com.homelab.household.app.screens.changes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homelab.household.app.util.ObserveEvents
import com.homelab.household.presentation.memories.ChangesToCheckEvent
import com.homelab.household.presentation.memories.ChangesToCheckViewModel
import org.koin.compose.viewmodel.koinViewModel

/** Changes to check, opened from the band on the memory page. */
@Composable
fun ChangesToCheckScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ChangesToCheckViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // The way out of the page, a tap the ViewModel turned into navigation.
    ObserveEvents(viewModel.events) { event ->
        when (event) {
            ChangesToCheckEvent.Back -> onBack()
        }
    }

    ChangesToCheckContent(state = state, onAction = viewModel::onAction, modifier = modifier)
}
