package com.homelab.household.app.screens.chats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homelab.household.app.util.ObserveEvents
import com.homelab.household.presentation.chats.ChatsEvent
import com.homelab.household.presentation.chats.ChatsViewModel
import org.koin.compose.viewmodel.koinViewModel

/** Every conversation, and the search over them. */
@Composable
fun ChatsScreen(
    onOpen: (String) -> Unit,
    onNewChat: () -> Unit,
    tabs: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onUnlockSecretChats: () -> Unit = {},
) {
    val viewModel: ChatsViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Reloaded on every arrival rather than once: a conversation you just had is the one you are
    // most likely to be coming back to look for, and back from the PIN the titles are open.
    LaunchedEffect(Unit) { viewModel.load() }

    // The ways out of the list, each a tap the ViewModel turned into navigation.
    ObserveEvents(viewModel.events) { event ->
        when (event) {
            is ChatsEvent.Open -> onOpen(event.sessionId)
            ChatsEvent.NewChat -> onNewChat()
            ChatsEvent.UnlockSecretChats -> onUnlockSecretChats()
        }
    }

    ChatsContent(
        state = state,
        onAction = viewModel::onAction,
        tabs = tabs,
        modifier = modifier,
    )
}
