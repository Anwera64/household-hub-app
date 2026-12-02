package com.homelab.household.app.screens.changepin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homelab.household.app.util.ObserveEvents
import com.homelab.household.presentation.changepin.ChangePinEvent
import com.homelab.household.presentation.changepin.ChangePinViewModel
import org.koin.compose.viewmodel.koinViewModel

/** Changing your own PIN. Every other device signs out; this one keeps going. */
@Composable
fun ChangePinScreen(
    onBack: () -> Unit,
    onChange: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ChangePinViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // The ways out of the screen, each a tap the ViewModel turned into navigation.
    ObserveEvents(viewModel.events) { event ->
        when (event) {
            ChangePinEvent.Changed -> onChange()
            ChangePinEvent.Back -> onBack()
        }
    }

    ChangePinContent(
        state = state,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}
