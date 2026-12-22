package com.homelab.household.app.screens.conversation

import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.IntOffset
import com.homelab.household.app.components.AnswerText
import com.homelab.household.app.components.EmptyState
import com.homelab.household.app.components.EmptyStateAction
import com.homelab.household.app.components.HearthScaffold
import com.homelab.household.app.components.HearthTopBar
import com.homelab.household.app.components.MessageBubble
import com.homelab.household.app.components.MessageComposer
import com.homelab.household.app.components.NotSentReceipt
import com.homelab.household.app.components.SecondaryButton
import com.homelab.household.app.components.SentReceipt
import com.homelab.household.app.components.SlowLine
import com.homelab.household.app.components.StepsFold
import com.homelab.household.app.components.ThinkingDots
import com.homelab.household.app.components.ToolRecordLine
import com.homelab.household.app.components.ToolRunningChip
import com.homelab.household.app.components.TurnStatusLine
import com.homelab.household.app.icons.HearthIcon
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.conversation_agents_failed
import com.homelab.household.app.resources.conversation_agents_unreachable
import com.homelab.household.app.resources.conversation_back
import com.homelab.household.app.resources.conversation_composer_idle
import com.homelab.household.app.resources.conversation_composer_leave
import com.homelab.household.app.resources.conversation_composer_no_agent
import com.homelab.household.app.resources.conversation_composer_secret
import com.homelab.household.app.resources.conversation_composer_waiting
import com.homelab.household.app.resources.conversation_failed_line
import com.homelab.household.app.resources.conversation_failed_title
import com.homelab.household.app.resources.conversation_greeting
import com.homelab.household.app.resources.conversation_load_failed_line
import com.homelab.household.app.resources.conversation_load_failed_title
import com.homelab.household.app.resources.conversation_load_unreachable_line
import com.homelab.household.app.resources.conversation_load_unreachable_title
import com.homelab.household.app.resources.conversation_reconnecting
import com.homelab.household.app.resources.conversation_reconnecting_detail
import com.homelab.household.app.resources.conversation_reload_failed
import com.homelab.household.app.resources.conversation_reload_unreachable
import com.homelab.household.app.resources.conversation_retry_answer_failed
import com.homelab.household.app.resources.conversation_retry_answer_unreachable
import com.homelab.household.app.resources.conversation_secret_failed
import com.homelab.household.app.resources.conversation_secret_unreachable
import com.homelab.household.app.resources.conversation_start_failed
import com.homelab.household.app.resources.conversation_start_unreachable
import com.homelab.household.app.resources.conversation_still_working
import com.homelab.household.app.resources.conversation_still_working_detail
import com.homelab.household.app.resources.conversation_thinking
import com.homelab.household.app.resources.conversation_thought
import com.homelab.household.app.resources.conversation_try_again
import com.homelab.household.app.resources.conversation_undo_automatic_failed
import com.homelab.household.app.resources.conversation_undo_automatic_unreachable
import com.homelab.household.app.resources.conversation_unreachable_line
import com.homelab.household.app.resources.conversation_unreachable_title
import com.homelab.household.app.resources.conversation_waking_up
import com.homelab.household.app.resources.secret_marker_ended
import com.homelab.household.app.resources.secret_marker_from_here
import com.homelab.household.app.resources.tool_card_hold
import com.homelab.household.app.theme.HearthTheme
import com.homelab.household.app.theme.LocalHearthMotion
import com.homelab.household.app.theme.PreviewDayNight
import com.homelab.household.app.theme.StillMotion
import com.homelab.household.app.util.WaitPhase
import com.homelab.household.app.util.rememberWaitPhase
import com.homelab.household.domain.model.AnswerPart
import com.homelab.household.domain.model.ChatMessage
import com.homelab.household.domain.model.HubTool
import com.homelab.household.domain.model.MessageRole
import com.homelab.household.domain.model.MessageStatus
import com.homelab.household.domain.model.TurnFailureReason
import com.homelab.household.presentation.chatsession.AgentsProblem
import com.homelab.household.presentation.chatsession.CardTimes
import com.homelab.household.presentation.chatsession.ChatProblem
import com.homelab.household.presentation.chatsession.ChatSessionAction
import com.homelab.household.presentation.chatsession.ChatSessionUiState
import com.homelab.household.presentation.chatsession.LoadFailure
import com.homelab.household.presentation.chatsession.TurnState
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

const val CONVERSATION_TRANSCRIPT_TAG = "ConversationTranscript"

/** The Undo line's place in the transcript, which no message id can take. */
private const val MADE_AUTOMATIC_KEY = "made-automatic"
private const val SECRET_OFFER_KEY = "secret-offer"

/** The answer being written, as the end of the transcript; its item has no key of its own. */
private const val TURN_KEY = "turn"

/** Where the transcript is scrolled to, and how many rows it was laid out around there. */
private data class TranscriptPlace(
    val firstRow: Int,
    val offset: Int,
    val rowCount: Int,
)

private fun LazyListState.placeAmong(rowCount: Int) =
    TranscriptPlace(firstVisibleItemIndex, firstVisibleItemScrollOffset, rowCount)

/** Whether the last of [rowCount] rows is on screen, even partly, or null before there is any layout to ask. */
private fun LazyListState.showsLastOf(rowCount: Int): Boolean? =
    layoutInfo.visibleItemsInfo
        .lastOrNull()
        ?.let { it.index >= rowCount - 1 }

/**
 * A conversation, and a new one — the same screen.
 *
 * New Chat is this with no messages in it: the agent's greeting where the transcript will be, and
 * the same header and composer. Nothing is created on the hub until the first message is sent.
 *
 * The composer is what reports the turn's state. It is never dimmed (design notes §2): while an
 * answer is being written it keeps its colour and its placeholder says what it is waiting for,
 * because a send at that moment would answer 409 and failing at it would be worse than saying so.
 *
 * Stateless — [ConversationScreen] owns the ViewModel. Everything the member does goes to it as one
 * [ChatSessionAction].
 */
@Composable
fun ConversationContent(
    state: ChatSessionUiState,
    onAction: (ChatSessionAction) -> Unit,
    modifier: Modifier = Modifier,
    memberName: String = "",
    /** When a Remember or Forget card's memory was noted, and the day and time of its event, on this phone. */
    cardTimes: CardTimes = CardTimes.None,
) {
    val colors = HearthTheme.colors
    val type = HearthTheme.typography
    val transcript = rememberLazyListState()

    // iOS has no back button to hide the keyboard, and the composer's return key sends, so the
    // conversation lets it go as Messages does: a tap (HearthScaffold's, for every screen) or a
    // drag of the transcript. Only a finger drags; following an answer as it arrives scrolls
    // without one, so it never takes the keyboard away from someone typing.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(transcript, focusManager) {
        transcript.interactionSource.interactions
            .filterIsInstance<DragInteraction.Start>()
            .collect { focusManager.clearFocus() }
    }

    // A live turn with nothing saying it is still going: no word back yet, the model thinking, or
    // a tool done and the next words not here. It obeys the same four beats as every other wait
    // (design notes §6.21), so a quick hub, or a pause between words, draws none of it.
    val thinking = state.isWaitingForWords
    val thinkingPhase = rememberWaitPhase(thinking)

    // "Slow" is timed on silence alone. A model visibly thinking or using a tool is busy, not
    // slow, and a cold load is the one wait where nothing at all comes back. When the hub has
    // said the agent is waking up, the screen says so instead, and the line holds back until a
    // load runs past the slowest measured (homelab#275).
    val silentPhase = rememberWaitPhase(state.isSilent)
    val wakingPhase = rememberWaitPhase(state.isWakingUp, slow = HearthTheme.motion.wakingSlow)
    val slowPhase = if (wakingPhase == WaitPhase.Slow) WaitPhase.Slow else silentPhase

    val latestQuestionId = state.messages.lastOrNull { it.role == MessageRole.USER }?.id

    // How many messages the list was last laid out around, so that "were you at the bottom?" can
    // be asked about what was there before this change.
    var seenCount by remember { mutableIntStateOf(0) }

    // What the transcript ended on then: the answer being written, or its last row.
    var seenEnd by remember { mutableStateOf<Any?>(null) }

    // Where the list was when its end was last on screen. The keyboard shortens the list from below
    // without scrolling it, so a short last row goes out of sight while the list is still here.
    var endSeenAt by remember { mutableStateOf<TranscriptPlace?>(null) }
    LaunchedEffect(transcript) {
        snapshotFlow { transcript.placeAmong(seenCount).takeIf { transcript.showsLastOf(seenCount) == true } }
            .filterNotNull()
            .collect { endSeenAt = it }
    }

    // Counted from the state rather than read off the layout, because the first pass runs before
    // there is any layout to read and the answer is already on screen by then.
    val turnIsDrawn = state.streamingMessage != null || state.turnState == TurnState.Failed
    val lookedOverDrawn = state.session?.lookedOver != null && state.lookedOverAt != null
    val secret = state.isSecret

    // How many messages come before the look-over line: through the last one it read, or all of them
    // when that message isn't in the transcript.
    val lookedOverCut =
        state.session?.lookedOver?.let { line ->
            state.messages.indexOfLast { it.id == line.throughMessageId }.takeIf { it >= 0 }?.plus(1)
        } ?: state.messages.size

    // The messages with the look-over line, the secret markers and any locked part between them.
    val rows = transcriptRows(state.messages, state.secretParts, lookedOverCut.takeIf { lookedOverDrawn })
    val itemCount = rows.size + if (turnIsDrawn) 1 else 0
    val end = if (turnIsDrawn) TURN_KEY else rows.lastOrNull()?.key

    // An answer arrives faster than anyone reads it, and it arrives at the bottom: without this the
    // words land below the fold and the screen sits still while the agent talks.
    // Thinking, a tool and the steps grow the answer too, before a single word of it arrives. So
    // do the dots and the slow line, a beat after the wait begins rather than with it, which is
    // why their phases are keys: without them "Thinking" appeared behind the composer.
    LaunchedEffect(
        itemCount,
        state.streamingMessage,
        state.turnState,
        state.isThinking,
        state.activeTool,
        state.parts,
        thinkingPhase,
        slowPhase,
    ) {
        if (itemCount == 0) return@LaunchedEffect

        // Were you at the end of what was already there? Asked against the count from before this
        // change, which is the whole point: the answer is the same whether or not the list has
        // been measured around the new words yet. Asking instead whether the list can still
        // scroll forward, as this used to, reads the layout after the answer is already in it,
        // so it always says yes: the screen followed nothing, and a chat you have been having
        // for weeks opened on its first message.
        //
        // Nothing visible yet means nothing has been scrolled away from, so it follows: that is
        // how a conversation opens on its newest message.
        //
        // Only scrolling leaves the end. The keyboard opening can hide the last row, but the list
        // hasn't moved since that row was on screen, so it still counts as being there.
        val atEnd =
            transcript.showsLastOf(seenCount) != false || transcript.placeAmong(seenCount) == endSeenAt
        // Rows that came or went above the end, like a secret part opening or folding back, are not
        // new talk. The list keeps its place by key, and following would snap the view away from
        // the part just opened.
        val onlyTheMiddleChanged = itemCount != seenCount && end == seenEnd
        seenCount = itemCount
        seenEnd = end

        // Scroll up to re-read something and the answer keeps arriving without dragging you back
        // down; return to the bottom and it picks the thread up again. Forcing it would make a
        // long answer impossible to read back while it is still being written.
        if (!atEnd || onlyTheMiddleChanged) return@LaunchedEffect

        // On its way to the new end: if another change restarts this before it scrolls, the list
        // still counts as being there.
        endSeenAt = transcript.placeAmong(itemCount)

        // Wait until the list has actually measured these items. Opening a conversation delivers
        // the whole transcript in one go, and a scroll asked for before there is any layout lands
        // against a height of nothing.
        snapshotFlow { transcript.layoutInfo.totalItemsCount }.first { it >= itemCount }

        // The last item is the answer itself and grows as it arrives, so this asks for its end
        // rather than its start; the offset is clamped to however tall it has become.
        transcript.scrollToItem(itemCount - 1, Int.MAX_VALUE)
    }

    if (state.askingToTurnOffSecret) {
        SecretOffSheet(
            onKeep = { onAction(ChatSessionAction.KeepSecret) },
            onTurnOff = { dontAskAgain -> onAction(ChatSessionAction.ConfirmSecretOff(dontAskAgain)) },
        )
    }

    HearthScaffold(
        modifier = modifier,
        header = {
            // A new chat can start secret too: the hub creates it so with the first message.
            // A chat that couldn't load has no name to show, and nothing to make secret.
            ConversationTopBar(
                state = state,
                secret = secret,
                onAction = onAction,
                showsChat = state.loadFailure == null,
            )
        },
        bottomBar = bottomBar@{
            // Nothing to answer in a chat that couldn't load, and a Send there would start a new one.
            if (state.loadFailure != null) return@bottomBar
            Column {
                // Under the composer, where the problem is — and the message it refused is still
                // sitting in the field above, so it can simply be sent again.
                // A card is waiting: the message stays in the field, and this says what to do first.
                val failure =
                    if (state.holdingForCard) stringResource(Res.string.tool_card_hold) else state.problem?.words()
                if (failure != null) {
                    Text(
                        text = failure,
                        style = type.caption,
                        color = colors.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = HearthTheme.spacing.xl,
                                end = HearthTheme.spacing.xl,
                                bottom = HearthTheme.spacing.sm,
                            ),
                    )
                }
                MessageComposer(
                    value = state.composerText,
                    // A secret chat's one sign at the edge of the screen, where you type.
                    dashed = secret,
                    onValueChange = { onAction(ChatSessionAction.ComposerTextChanged(it)) },
                    onSend = {
                        if (state.canSend && state.composerText.isNotBlank()) {
                            onAction(ChatSessionAction.Send(state.composerText))
                        }
                    },
                    placeholder =
                        when (state.turnState) {
                            // It refuses a send while an answer is written, so it says so: keeping
                            // its idle words while refusing read as a composer that was broken.
                            TurnState.Streaming, TurnState.Reconnecting -> {
                                stringResource(Res.string.conversation_composer_waiting)
                            }

                            TurnState.StillWorking -> {
                                stringResource(Res.string.conversation_composer_leave)
                            }

                            else -> {
                                if (secret) {
                                    stringResource(Res.string.conversation_composer_secret)
                                } else if (state.agentUnknown) {
                                    stringResource(Res.string.conversation_composer_no_agent)
                                } else {
                                    stringResource(Res.string.conversation_composer_idle, state.agentName)
                                }
                            }
                        },
                )
            }
        },
    ) { padding ->
        val loadFailure = state.loadFailure
        if (loadFailure != null) {
            ChatLoadFailure(
                failure = loadFailure,
                onAction = onAction,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
            return@HearthScaffold
        }

        if (state.isNew) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(HearthTheme.spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.md, Alignment.CenterVertically),
            ) {
                var picking by rememberSaveable { mutableStateOf(false) }
                AgentAvatarButton(
                    avatar = state.agentAvatar,
                    onChangeAgent = if (state.canChangeAgent) ({ picking = true }) else null,
                )
                if (picking && state.canChangeAgent) {
                    AgentPickerSheet(
                        agents = state.agents,
                        selectedAgentId = state.selectedAgentId,
                        problem = state.agentsProblem,
                        currentAgentName = state.agentName,
                        onSelect = { agentId ->
                            onAction(ChatSessionAction.SelectAgent(agentId))
                            picking = false
                        },
                        onRetry = { onAction(ChatSessionAction.RetryAgents) },
                        onDismiss = { picking = false },
                    )
                }
                Text(
                    text = stringResource(Res.string.conversation_greeting, memberName),
                    style = type.hero,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                // With nobody to talk to yet, the tagline's place says why, with Try again
                // (canvas: New chat · can't reach the hub, no agent yet — app#92).
                val agentsProblem = state.agentsProblem.takeIf { state.agentUnknown }
                Text(
                    text =
                        when (agentsProblem) {
                            AgentsProblem.Unreachable -> stringResource(Res.string.conversation_agents_unreachable)
                            AgentsProblem.NoList -> stringResource(Res.string.conversation_agents_failed)
                            null -> state.agentTagline
                        },
                    style = type.body,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = HearthTheme.size.readingWidth),
                )
                if (agentsProblem != null) {
                    SecondaryButton(
                        text = stringResource(Res.string.conversation_try_again),
                        onClick = { onAction(ChatSessionAction.RetryAgents) },
                        icon = HearthIcon.Retry,
                    )
                }
                // A chat starting secret says so under the greeting (canvas NewChatSecret).
                if (secret) {
                    SecretMarker(modifier = Modifier.padding(top = HearthTheme.spacing.sm))
                }
            }
            return@HearthScaffold
        }

        // A message as the transcript draws it, on either side of the quiet look-over line.
        val drawMessage: @Composable (ChatMessage) -> Unit = { message ->
            val undelivered =
                message.role == MessageRole.USER &&
                    (message.status == MessageStatus.FAILED_OFFLINE || message.status == MessageStatus.FAILED_ERROR)
            // The receipt belongs to the newest question only: under every one it is noise.
            val receipted = message.id == latestQuestionId && message.status == MessageStatus.SENT

            if (message.role == MessageRole.ASSISTANT) {
                // A fixed step can ask its question again only while this is the latest answer:
                // after a newer message the conversation has moved on (canvas: ToolFixedLater).
                // Finished, so its steps fold away and it reads as the answer.
                Answer(
                    parts = message.parts,
                    written = message.content,
                    folded = true,
                    onAction = onAction,
                    cardTimes = cardTimes,
                    askAgain = askAgainQuestion(state, message.id),
                )
            } else {
                MessageBubble(
                    content = message.content,
                    fromMe = message.role == MessageRole.USER,
                    status =
                        if (message.isPrivate && !message.isSecret) {
                            // It says the message arrived as well as where it stays, so no receipt.
                            { KeptPrivateLine() }
                        } else if (receipted) {
                            { SentReceipt() }
                        } else if (undelivered) {
                            // Only this case re-sends: the question itself never landed.
                            { NotSentReceipt(onRetry = { onAction(ChatSessionAction.Retry(message.id)) }) }
                        } else {
                            null
                        },
                )
            }
        }

        val motion = HearthTheme.motion
        val reveal = tween<Float>(durationMillis = motion.reveal.inWholeMilliseconds.toInt()).takeIf { motion.animate }
        val slide = tween<IntOffset>(durationMillis = motion.reveal.inWholeMilliseconds.toInt()).takeIf {
            motion.animate
        }

        LazyColumn(
            state = transcript,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag(CONVERSATION_TRANSCRIPT_TAG),
            contentPadding = PaddingValues(HearthTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.lg),
        ) {
            items(rows, key = { it.key }) { row ->
                // A secret part opening or folding back fades in place, and the rows below slide to
                // make room; every other row only slides, so talk arrives as it always has. The
                // locked band goes at once: its fade-out stuck on screen (#93).
                val fade = reveal.takeIf { row.fades }
                Box(
                    modifier = Modifier.animateItem(
                        fadeInSpec = fade,
                        placementSpec = slide,
                        fadeOutSpec = reveal.takeIf { row.fadesOut },
                    ),
                ) {
                    when (row) {
                        is TranscriptRow.Message -> {
                            drawMessage(row.message)
                        }

                        // After the last message the look-over read; the chat went on below it.
                        TranscriptRow.LookedOver -> {
                            val lookedOver = state.session?.lookedOver
                            val lookedOverAt = state.lookedOverAt
                            if (lookedOver != null && lookedOverAt != null) {
                                LookedOverLine(lookedOver, lookedOverAt, onOpen = {
                                    onAction(ChatSessionAction.OpenLookedOver)
                                })
                            }
                        }

                        is TranscriptRow.SecretStart -> {
                            if (row.live) SecretMarker() else SecretMarker(text = Res.string.secret_marker_from_here)
                        }

                        is TranscriptRow.SecretEnd -> {
                            SecretMarker(text = Res.string.secret_marker_ended, ended = true)
                        }

                        is TranscriptRow.LockedPart -> {
                            LockedSecretPart(messages = row.messages, onUnlock = { onAction(ChatSessionAction.Unlock) })
                        }
                    }
                }
            }

            // The answer being written, with whatever has become of it sitting where it stopped.
            if (state.streamingMessage != null || state.turnState == TurnState.Failed) {
                item {
                    // Nothing folded while it is being written: each step shows as it happens.
                    Answer(
                        parts = state.parts,
                        written = state.streamingMessage.orEmpty(),
                        folded = false,
                        onAction = onAction,
                        cardTimes = cardTimes,
                    ) {
                        val tool = state.activeTool
                        when {
                            // In the answer's place, because that is where the eye is waiting.
                            tool != null -> {
                                ToolRunningChip(stringResource(toolLabel(tool, state.activeToolAction).running))
                            }

                            thinking -> {
                                Thinking(
                                    thinkingPhase,
                                    slowPhase,
                                    wakingUp = state.isWakingUp,
                                    agentName = state.agentName,
                                )
                            }

                            else -> {
                                TurnStatus(state, onTryAgain = { onAction(ChatSessionAction.TryAgain) })
                            }
                        }
                    }
                }
            }

            // After the answer to the private message, until it is answered or the next message is sent.
            val secretOffer = state.secretOffer
            if (secretOffer != null) {
                item(key = SECRET_OFFER_KEY) {
                    SecretOfferCard(
                        secretOffer,
                        onAccept = { onAction(ChatSessionAction.AcceptSecretOffer) },
                        onDecline = { onAction(ChatSessionAction.DeclineSecretOffer) },
                    )
                }
            }

            // After the answer it belongs to, until the next message is sent.
            val madeAutomatic = state.madeAutomatic
            if (madeAutomatic != null) {
                item(key = MADE_AUTOMATIC_KEY) {
                    NowAutomaticLine(madeAutomatic, onUndo = { onAction(ChatSessionAction.UndoAutomatic) })
                }
            }
        }
    }
}

/**
 * A model working before its first word: "Thinking…", and the slow line only if it has said
 * nothing at all for eight seconds. Never its thoughts — they stream faster than anyone reads.
 *
 * While the agent is [wakingUp] — its model loading before the turn can start — the dots say
 * "Waking up {agent}…" instead (homelab#275). With no name to say, they stay on "Thinking…".
 */
@Composable
private fun Thinking(
    phase: WaitPhase,
    slowPhase: WaitPhase,
    wakingUp: Boolean,
    agentName: String,
) {
    val label =
        if (wakingUp && agentName.isNotBlank()) {
            stringResource(Res.string.conversation_waking_up, agentName)
        } else {
            stringResource(Res.string.conversation_thinking)
        }
    Column(verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.sm)) {
        if (phase != WaitPhase.Hidden) ThinkingDots(label = label)
        SlowLine(slowPhase)
    }
}

/**
 * An answer, drawn in the order it happened: its words, and between them the steps it took on
 * the way — each stretch of thinking and each tool, one quiet line each (design notes §6.5).
 *
 * The steps used to be drawn above the whole answer, so a tool used halfway through looked as if
 * it came first and the words either side of it ran together (#33). A [folded] answer — a finished
 * one — keeps each run of steps to a single "N steps" line where it happened.
 *
 * [written] is the answer as plain text, drawn as it always was when there are no parts to draw
 * it from: an answer saved before the hub kept them, or one whose words have not started yet.
 * [status] sits where the answer stopped. [askAgain] is the question a fixed step can ask again,
 * while this is the latest answer.
 */
@Composable
private fun Answer(
    parts: List<AnswerPart>,
    written: String,
    folded: Boolean,
    onAction: (ChatSessionAction) -> Unit,
    cardTimes: CardTimes,
    askAgain: String? = null,
    status: (@Composable () -> Unit)? = null,
) {
    val runs = parts.runs(written)
    Column(verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.sm)) {
        runs.forEachIndexed { index, run ->
            // Keyed by place, so each fold remembers its own open or closed.
            key(index) {
                when (run) {
                    is AnswerRun.Words -> {
                        AnswerText(content = run.text)
                    }

                    // Never folded away: it is the one thing in an answer waiting on you.
                    is AnswerRun.Card -> {
                        ToolApprovalCard(
                            card = run.card,
                            onDecide = { toolCallId, approved, edited ->
                                onAction(ChatSessionAction.Decide(toolCallId, approved, edited))
                            },
                            onApproveAutomatically = { toolCallId, edited ->
                                onAction(ChatSessionAction.ApproveAutomatically(toolCallId, edited))
                            },
                            memoryAge = cardTimes::memoryAge,
                            eventTime = cardTimes::eventTime,
                        )
                    }

                    // Nor is a fix: the one thing that gets the agent going again.
                    is AnswerRun.Fix -> {
                        ToolFixCard(
                            fix = run.fix,
                            onFix = { onAction(ChatSessionAction.ConnectCalendar) },
                            onAskAgain =
                                askAgain
                                    ?.takeIf { run.fix.fixed }
                                    ?.let { question -> { onAction(ChatSessionAction.AskAgain(question)) } },
                        )
                    }

                    is AnswerRun.Steps -> {
                        // A single step isn't folded: it is shown as it is (#40).
                        val label = if (folded) stepsLabel(run.steps) else null
                        if (label != null) {
                            StepsFold(label = stepsLabelText(label, run.steps.size), count = run.steps.size) {
                                Steps(run.steps)
                            }
                        } else {
                            // Out in the open, a step with a fix card after it would say twice what broke.
                            val shown = if (run.fixedAfter) run.steps.dropLast(1) else run.steps
                            if (shown.isNotEmpty()) Steps(shown)
                        }
                    }
                }
            }
        }
        if (status != null) {
            // Held clear of the steps above it, so waiting reads as the turn still going rather
            // than as one more step. Nothing above it, nothing to hold clear of.
            val clearance = if (runs.isEmpty()) Modifier else Modifier.padding(top = HearthTheme.spacing.sm)
            Box(modifier = clearance) { status() }
        }
    }
}

/** A stretch of an answer: its words, or the steps it took between them. */
private sealed interface AnswerRun {
    data class Words(
        val text: String,
    ) : AnswerRun

    /** [fixedAfter]: the last step failed and a fix card follows the run, saying what broke. */
    data class Steps(
        val steps: List<AnswerPart>,
        val fixedAfter: Boolean = false,
    ) : AnswerRun

    data class Card(
        val card: AnswerPart.Proposal,
    ) : AnswerRun

    data class Fix(
        val fix: ToolFix,
    ) : AnswerRun
}

/**
 * The question an answer was for, when it can still be asked again: the answer is the latest thing
 * in the chat, no turn is under way, and the member's own message sits just above it.
 */
private fun askAgainQuestion(
    state: ChatSessionUiState,
    answerId: String,
): String? {
    val messages = state.messages
    if (state.streamingMessage != null || messages.lastOrNull()?.id != answerId) return null
    val question = messages.getOrNull(messages.lastIndex - 1)
    return question?.takeIf { it.role == MessageRole.USER }?.content
}

/**
 * The parts grouped into stretches. With no words among them, [written] stands in for the words:
 * a message saved before parts were kept, or a live answer whose parts are all steps so far.
 *
 * A failed step the member can fix stays with its run and ends it, the fix card straight after.
 */
private fun List<AnswerPart>.runs(written: String): List<AnswerRun> {
    val runs = mutableListOf<AnswerRun>()
    var steps = mutableListOf<AnswerPart>()
    for (part in this) {
        when (part) {
            is AnswerPart.Text -> {
                if (steps.isNotEmpty()) runs += AnswerRun.Steps(steps)
                steps = mutableListOf()
                if (part.content.isNotBlank()) runs += AnswerRun.Words(part.content.trim())
            }

            is AnswerPart.Proposal -> {
                if (steps.isNotEmpty()) runs += AnswerRun.Steps(steps)
                steps = mutableListOf()
                runs += AnswerRun.Card(part)
            }

            is AnswerPart.ToolFailed -> {
                steps += part
                val fix = toolFix(part)
                if (fix != null) {
                    runs += AnswerRun.Steps(steps, fixedAfter = true)
                    steps = mutableListOf()
                    runs += AnswerRun.Fix(fix)
                }
            }

            // The agent offering Secret Mode is a silent step: the offer card says it, not a step.
            is AnswerPart.ToolDone -> {
                if (part.tool != HubTool.OFFER_SECRET_MODE) steps += part
            }

            else -> {
                steps += part
            }
        }
    }
    if (steps.isNotEmpty()) runs += AnswerRun.Steps(steps)
    if (runs.none { it is AnswerRun.Words } && written.isNotBlank()) runs += AnswerRun.Words(written)
    return runs
}

/** Each step on a line of its own, in the order it ran. */
@Composable
private fun Steps(steps: List<AnswerPart>) {
    Column(verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.xs)) {
        steps.forEach { step ->
            when (step) {
                is AnswerPart.Thought -> {
                    ToolRecordLine(
                        icon = HearthIcon.Streaming,
                        text = stringResource(Res.string.conversation_thought, step.seconds),
                    )
                }

                // What each tool found, or why it couldn't, and its own icon, red when it failed (#40).
                is AnswerPart.ToolDone -> {
                    ToolStepLine(step)
                }

                is AnswerPart.ToolFailed -> {
                    ToolStepLine(step)
                }

                // Not red: nothing failed, the member said no.
                is AnswerPart.Declined -> {
                    ToolStepLine(step)
                }

                is AnswerPart.Text, is AnswerPart.Proposal -> {}
            }
        }
    }
}

@Composable
private fun TurnStatus(
    state: ChatSessionUiState,
    onTryAgain: () -> Unit,
) {
    val colors = HearthTheme.colors
    val type = HearthTheme.typography
    when (state.turnState) {
        TurnState.Reconnecting -> {
            TurnStatusLine(
                label = stringResource(Res.string.conversation_reconnecting),
                detail = stringResource(Res.string.conversation_reconnecting_detail),
            )
        }

        TurnState.StillWorking -> {
            TurnStatusLine(
                label = stringResource(Res.string.conversation_still_working),
                detail = stringResource(Res.string.conversation_still_working_detail),
            )
        }

        TurnState.Failed -> {
            // A model host that is switched off is not a model that took too long.
            val (title, line) =
                if (state.failureReason == TurnFailureReason.AgentUnavailable) {
                    Res.string.conversation_unreachable_title to Res.string.conversation_unreachable_line
                } else {
                    Res.string.conversation_failed_title to Res.string.conversation_failed_line
                }
            Column(verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.sm)) {
                Text(
                    text = stringResource(title),
                    style = type.bodyStrong,
                    color = colors.error,
                )
                Text(
                    text = stringResource(line),
                    style = type.caption,
                    color = colors.textMuted,
                )
                // Never re-asks: the question is on the hub, only the answer is missing.
                SecondaryButton(
                    text = stringResource(Res.string.conversation_try_again),
                    onClick = onTryAgain,
                )
            }
        }

        TurnState.Idle, TurnState.Streaming, TurnState.AwaitingApproval -> {
            Unit
        }
    }
}

/**
 * Why a chat opened from the list couldn't be read, in place of it: canvas "Conversation ·
 * couldn't load", the same pattern as Memories when it can't be fetched.
 */
@Composable
private fun ChatLoadFailure(
    failure: LoadFailure,
    onAction: (ChatSessionAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (failure) {
            LoadFailure.Unreachable -> {
                EmptyState(
                    icon = HearthIcon.HubOffline,
                    title = stringResource(Res.string.conversation_load_unreachable_title),
                    line = stringResource(Res.string.conversation_load_unreachable_line),
                    action = chatReload(onAction),
                )
            }

            LoadFailure.Failed -> {
                EmptyState(
                    icon = HearthIcon.Error,
                    title = stringResource(Res.string.conversation_load_failed_title),
                    line = stringResource(Res.string.conversation_load_failed_line),
                    action = chatReload(onAction),
                )
            }
        }
    }
}

@Composable
private fun chatReload(onAction: (ChatSessionAction) -> Unit) =
    EmptyStateAction(stringResource(Res.string.conversation_try_again)) { onAction(ChatSessionAction.ReloadChat) }

/**
 * The chat's own top bar: back, who is answering, and the Secret Mode pill. The locked screen
 * wears it too, so Secret Mode can be turned off while the chat is locked.
 *
 * [showsChat] false leaves only Back: a chat that couldn't load has no name or Secret Mode to show.
 */
@Composable
internal fun ConversationTopBar(
    state: ChatSessionUiState,
    secret: Boolean,
    onAction: (ChatSessionAction) -> Unit,
    showsChat: Boolean = true,
) {
    val colors = HearthTheme.colors
    val type = HearthTheme.typography
    if (!showsChat) {
        HearthTopBar(
            onBack = { onAction(ChatSessionAction.Back) },
            backDescription = stringResource(Res.string.conversation_back),
        )
        return
    }
    HearthTopBar(
        onBack = { onAction(ChatSessionAction.Back) },
        backDescription = stringResource(Res.string.conversation_back),
        actions = {
            SecretPill(
                on = secret,
                onTurnOn = { onAction(ChatSessionAction.TurnOnSecret) },
                onTurnOff = { onAction(ChatSessionAction.TurnOffSecret) },
            )
        },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(HearthTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.agentAvatar.isNotEmpty()) {
                Text(text = state.agentAvatar, style = type.glyphSm)
            }
            // No chevron: a conversation is bound to one agent, so there is nothing to open. A new
            // chat that couldn't find one has no name to show, so no title rather than a blank one.
            if (state.agentName.isNotBlank()) {
                Text(text = state.agentName, style = type.heading, color = colors.textPrimary)
            }
        }
    }
}

/** A new chat that couldn't find anyone to talk to: nobody is chosen, and nothing exists yet. */
private val ChatSessionUiState.agentUnknown: Boolean
    get() = session == null && selectedAgentId == null

/** What didn't happen, in the app's own words: never the exception's, which named the hub's host. */
@Composable
private fun ChatProblem.words(): String {
    val (unreachableWords, failedWords) =
        when (this) {
            is ChatProblem.StartChat -> {
                Res.string.conversation_start_unreachable to Res.string.conversation_start_failed
            }

            is ChatProblem.RetryAnswer -> {
                Res.string.conversation_retry_answer_unreachable to Res.string.conversation_retry_answer_failed
            }

            is ChatProblem.UndoAutomatic -> {
                Res.string.conversation_undo_automatic_unreachable to Res.string.conversation_undo_automatic_failed
            }

            is ChatProblem.ToggleSecret -> {
                Res.string.conversation_secret_unreachable to Res.string.conversation_secret_failed
            }

            is ChatProblem.Reload -> {
                Res.string.conversation_reload_unreachable to Res.string.conversation_reload_failed
            }
        }
    return stringResource(if (unreachable) unreachableWords else failedWords)
}

/**
 * Motion off, because a preview draws one frame: with it on, every wait is still inside its hold
 * and the thinking states draw an empty bubble. `ThinkingDotsPreview` shows the dots moving.
 */
@PreviewDayNight
@Composable
private fun ConversationContentPreview(
    @PreviewParameter(ConversationUiStateProvider::class) state: ChatSessionUiState,
) {
    HearthTheme {
        CompositionLocalProvider(LocalHearthMotion provides StillMotion) {
            ConversationContent(
                state = state,
                onAction = {},
                memberName = "Emma",
            )
        }
    }
}
