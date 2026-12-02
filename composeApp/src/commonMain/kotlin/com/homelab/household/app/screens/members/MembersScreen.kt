package com.homelab.household.app.screens.members

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homelab.household.app.util.ObserveEvents
import com.homelab.household.domain.model.Member
import com.homelab.household.presentation.members.MemberRow
import com.homelab.household.presentation.members.MembersEvent
import com.homelab.household.presentation.members.MembersViewModel
import org.koin.compose.viewmodel.koinViewModel

/** Everyone who lives on this hub, and what you may do about them. */
@Composable
fun MembersScreen(
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onResetPin: (Member) -> Unit,
    onRemove: (Member) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: MembersViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ObserveEvents(viewModel.events) { event ->
        when (event) {
            MembersEvent.Back -> onBack()
            MembersEvent.Invite -> onInvite()
            is MembersEvent.ResetPin -> onResetPin(event.row.toMember())
            is MembersEvent.Remove -> onRemove(event.row.toMember())
        }
    }

    MembersContent(state = state, onAction = viewModel::onAction, modifier = modifier)
}

private fun MemberRow.toMember() = Member(id = id, name = name, avatarColor = avatarColor)
