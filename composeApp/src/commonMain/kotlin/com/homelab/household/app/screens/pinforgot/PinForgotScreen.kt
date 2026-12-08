package com.homelab.household.app.screens.pinforgot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homelab.household.app.util.ObserveEvents
import com.homelab.household.domain.model.Member
import com.homelab.household.presentation.pinforgot.PinForgotEvent
import com.homelab.household.presentation.pinforgot.PinForgotViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** How to get back in when the six digits have gone. */
@Composable
fun PinForgotScreen(
    member: Member,
    onBack: () -> Unit,
    onHaveCode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: PinForgotViewModel = koinViewModel(parameters = { parametersOf(member) })
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ObserveEvents(viewModel.events) { event ->
        when (event) {
            PinForgotEvent.HaveCode -> onHaveCode()
            PinForgotEvent.Back -> onBack()
        }
    }

    PinForgotContent(state = state, onAction = viewModel::onAction, modifier = modifier)
}
