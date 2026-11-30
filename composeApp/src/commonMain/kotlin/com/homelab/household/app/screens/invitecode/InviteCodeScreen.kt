package com.homelab.household.app.screens.invitecode

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homelab.household.app.util.ObserveEvents
import com.homelab.household.domain.model.InvitePreview
import com.homelab.household.presentation.invitecode.InviteCodeEvent
import com.homelab.household.presentation.invitecode.InviteCodeViewModel
import org.koin.compose.viewmodel.koinViewModel

/** Typing the code that gets someone into the household. */
@Composable
fun InviteCodeScreen(
    onBack: () -> Unit,
    onInvite: (InvitePreview, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: InviteCodeViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ObserveEvents(viewModel.events) { event ->
        when (event) {
            is InviteCodeEvent.GoToJoin -> onInvite(event.preview, event.code)
            InviteCodeEvent.Back -> onBack()
        }
    }

    InviteCodeContent(
        state = state,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}
