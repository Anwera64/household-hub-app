package com.homelab.household.presentation.chatsession

import com.homelab.household.domain.model.ProposalDetails

/** What the member does in a chat, or on its locked screen. [ChatSessionViewModel.onAction] handles each. */
sealed interface ChatSessionAction {
    /** The words in the message box changed. */
    data class ComposerTextChanged(
        val text: String,
    ) : ChatSessionAction

    /** Send, with what is in the box. */
    data class Send(
        val text: String,
    ) : ChatSessionAction

    /**
     * "Not sent" under a question that never reached the hub, named by its [messageId]: its words go
     * again, and the failed copy gives way to the new one.
     */
    data class Retry(
        val messageId: String,
    ) : ChatSessionAction

    /** A fixed step's "Ask again": the question the answer was for goes again. */
    data class AskAgain(
        val question: String,
    ) : ChatSessionAction

    /** Try again under an answer that failed. It never re-asks: only the answer is missing. */
    data object TryAgain : ChatSessionAction

    data object Back : ChatSessionAction

    /** An agent picked for a new chat, before its first message. */
    data class SelectAgent(
        val agentId: String,
    ) : ChatSessionAction

    /** The agent list failed: ask for it again. */
    data object RetryAgents : ChatSessionAction

    /** An answer on an approval card, as proposed or as [edited]. */
    data class Decide(
        val toolCallId: String,
        val approved: Boolean,
        val edited: ProposalDetails? = null,
    ) : ChatSessionAction

    /** Approve, with "don't ask again" ticked. */
    data class ApproveAutomatically(
        val toolCallId: String,
        val edited: ProposalDetails? = null,
    ) : ChatSessionAction

    /** Undo on the line saying a kind of step is now automatic. */
    data object UndoAutomatic : ChatSessionAction

    /** Connect a calendar, on a fix card. */
    data object ConnectCalendar : ChatSessionAction

    /** The quiet look-over line: "Remembered from this chat" opens. */
    data object OpenLookedOver : ChatSessionAction

    /** That sheet closed: its answers change the line's counts. */
    data object CloseLookedOver : ChatSessionAction

    /** "All memories" in that sheet. */
    data object AllMemories : ChatSessionAction

    /** The header's OFF pill: make this chat secret from here on. */
    data object TurnOnSecret : ChatSessionAction

    /** The header's ON pill: turn Secret Mode off, after the sheet unless the member said not to ask. */
    data object TurnOffSecret : ChatSessionAction

    /** "Keep secret" on that sheet, or the sheet dismissed. */
    data object KeepSecret : ChatSessionAction

    /** "Turn off" on that sheet, with whether "Don't ask again" was ticked. */
    data class ConfirmSecretOff(
        val dontAskAgain: Boolean,
    ) : ChatSessionAction

    /** "Make it secret" on the card offering Secret Mode after a private message. */
    data object AcceptSecretOffer : ChatSessionAction

    /** "Not now" on that card. */
    data object DeclineSecretOffer : ChatSessionAction

    /** Unlock, on a locked secret part or the locked screen: the secret chats PIN pad, over the chat. */
    data object Unlock : ChatSessionAction

    /** Try again on a chat that couldn't load. */
    data object ReloadChat : ChatSessionAction
}
