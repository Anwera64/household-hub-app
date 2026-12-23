package com.homelab.household.app.screens.conversation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.ResultEffect
import com.homelab.household.app.navigation.CalendarConnected
import com.homelab.household.app.navigation.SecretChatsUnlocked
import com.homelab.household.app.util.ObserveEvents
import com.homelab.household.presentation.chatsession.ChatSessionAction
import com.homelab.household.presentation.chatsession.ChatSessionEvent
import com.homelab.household.presentation.chatsession.ChatSessionViewModel
import com.homelab.household.presentation.profile.ProfileViewModel
import org.koin.compose.viewmodel.koinViewModel

/**
 * A conversation, or a new one.
 *
 * An answer left waiting — the stream dropped, or past a minute and still working — keeps being
 * asked for while the chat is on screen, so it lands when the hub finishes it. Leaving the screen
 * (locking the phone, another app, another page on top) stops the asking; nothing is lost by that,
 * since the hub finishes the turn whether or not the phone is listening.
 *
 * Coming back — unlocking the phone, most often — asks for the rest of any answer that was left
 * waiting, so it carries on from the last word rather than waiting out a retry.
 *
 * Locked, a chat with everything in it secret shows the locked screen; one with anything ordinary
 * shows that, each secret part folded into a band. The PIN pad is never drawn here: Unlock, or a
 * send in a chat the phone holds no unlock for (or the hub refused as locked), asks
 * [onUnlockSecretChats] for the secret chats pad over the chat, with `thenSend` for the send.
 *
 * A new chat opened with a [firstMessage] sends it by itself, once.
 */
@Composable
fun ConversationScreen(
    sessionId: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    firstMessage: String? = null,
    onConnectCalendar: () -> Unit = {},
    onAllMemories: () -> Unit = {},
    onUnlockSecretChats: (thenSend: Boolean) -> Unit = {},
) {
    val viewModel: ChatSessionViewModel = koinViewModel()
    val profileViewModel: ProfileViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val profile by profileViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(sessionId) { viewModel.open(sessionId, firstMessage) }
    // Back from the memory page: answers made there change the quiet line.
    LaunchedEffect(viewModel) { viewModel.onShown() }
    // Back from connecting a calendar from a fix card: the hub has marked those steps fixed.
    ResultEffect<CalendarConnected> { viewModel.refresh() }
    // Back from the secret chats PIN pad with the right PIN: the chat opens in place, and a send
    // held for the PIN goes.
    ResultEffect<SecretChatsUnlocked> { viewModel.unlocked(it.thenSend) }
    // A send held for the PIN: the words stay in the box, and the pad opens once. The box lets go
    // of the keyboard first: it stays composed under the pad until the transition ends, and the
    // keyboard would cover the pad's bottom rows until then.
    val askForThePad by rememberUpdatedState(onUnlockSecretChats)
    val focusManager = LocalFocusManager.current
    LaunchedEffect(state.askingForPinToSend) {
        if (state.askingForPinToSend) {
            focusManager.clearFocus()
            askForThePad(true)
            viewModel.pinPadAsked()
        }
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.onForeground()
        onPauseOrDispose { viewModel.onBackground() }
    }
    // The ways out of the chat, each a tap the ViewModel turned into navigation.
    ObserveEvents(viewModel.events) { event ->
        when (event) {
            ChatSessionEvent.Back -> onBack()
            ChatSessionEvent.ConnectCalendar -> onConnectCalendar()
            ChatSessionEvent.AllMemories -> onAllMemories()
            is ChatSessionEvent.UnlockSecretChats -> onUnlockSecretChats(event.thenSend)
        }
    }

    // All secret and locked: its own screen, never the new-chat one, with nothing to type into.
    if (state.isLocked) {
        LockedChatContent(state = state, onAction = viewModel::onAction, modifier = modifier)
        return
    }

    // "Remembered from this chat". Closing it recounts the quiet line, since answers inside change it.
    val lookedOverSession = state.session?.id
    if (state.lookingOver && lookedOverSession != null) {
        LookedOverSheet(
            sessionId = lookedOverSession,
            onDismiss = { viewModel.onAction(ChatSessionAction.CloseLookedOver) },
            onAllMemories = { viewModel.onAction(ChatSessionAction.AllMemories) },
        )
    }

    ConversationContent(
        state = state,
        onAction = viewModel::onAction,
        memberName = profile.member?.fullName.orEmpty(),
        cardTimes = viewModel.cardTimes,
        modifier = modifier,
    )
}
