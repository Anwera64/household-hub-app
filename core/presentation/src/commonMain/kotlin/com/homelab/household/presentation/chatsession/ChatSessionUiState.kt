package com.homelab.household.presentation.chatsession

import com.homelab.household.domain.model.AnswerPart
import com.homelab.household.domain.model.ChatMessage
import com.homelab.household.domain.model.ConversationSession
import com.homelab.household.domain.model.MessageRole
import com.homelab.household.domain.model.ProposalStatus
import com.homelab.household.domain.model.ToolAction
import com.homelab.household.domain.model.TurnFailureReason
import com.homelab.household.presentation.memories.LocalTime

/**
 * How the answer being written is going.
 *
 * A turn used to be "streaming or not", which could not express the three ways it ends badly, so
 * every failure was written onto the user's message instead — telling someone their question
 * failed when it had plainly arrived. What broke is the answer, and this is where that lives.
 */
sealed interface TurnState {
    /** Nothing is being answered. The composer is free. */
    data object Idle : TurnState

    /** Words are arriving. */
    data object Streaming : TurnState

    /** The stream died after at least one word; the hub is still writing and we are fetching it. */
    data object Reconnecting : TurnState

    /** Past the active wait. The turn is still running, and leaving the chat is fine. */
    data object StillWorking : TurnState

    /** The question arrived, the answer did not. The one case worth offering to do again. */
    data object Failed : TurnState

    /**
     * The answer is paused on its approval cards (slice 4): saved, and waiting on the member. The
     * turn carries on, as the same answer, once every card has been answered.
     */
    data object AwaitingApproval : TurnState
}

/**
 * Why the chat is offering to go secret: the hub judged the question private, or the agent
 * noticed it sounded private and offered. The card's words say which.
 */
enum class SecretOffer {
    Judged,
    Agent,
}

/** A write agents now do for the member without asking: adding events, say. */
data class AutomaticWrite(
    val tool: String,
    val action: ToolAction,
)

/**
 * One stretch of a chat said in secret: the messages from [from] up to [until], or on to the end
 * while the chat is still secret ([until] null). A chat turned on and off again has one per turn.
 */
data class SecretPart(
    val from: Int,
    val until: Int? = null,
)

/** Why a chat opened from the list couldn't be read: the screen says so in place of the chat. */
enum class LoadFailure {
    /** The hub couldn't be reached. */
    Unreachable,

    /** The hub answered with an error. */
    Failed,
}

/** Why the agents a new chat could talk to didn't load: the picker and the greeting say which. */
enum class AgentsProblem {
    /** The hub couldn't be reached, so nobody can be listed until it's back. */
    Unreachable,

    /** The hub answered but didn't send the list. */
    NoList,
}

data class ChatSessionUiState(
    val isLoading: Boolean = false,
    val session: ConversationSession? = null,
    /** When the chat was last looked over, on the phone's clock: the quiet line's "10:52". */
    val lookedOverAt: LocalTime? = null,
    /** "Remembered from this chat" is open over the chat. */
    val lookingOver: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    val streamingMessage: String? = null,
    /**
     * What is typed but not yet sent.
     *
     * It lives here rather than in the composer because only this knows when a message has really
     * gone. The screen used to clear it the moment Send was tapped, so a send that failed took the
     * message with it and looked like nothing had happened at all — and nothing typed is ever
     * cleared (design notes §2).
     */
    val composerText: String = "",
    val turnState: TurnState = TurnState.Idle,
    /**
     * Why the hub says the turn failed, while it is [TurnState.Failed]: an agent that cannot be
     * reached is a different sentence on screen. Null when no hub said why — a wait that broke, or
     * a turn found dead on opening the chat.
     */
    val failureReason: TurnFailureReason? = null,
    /**
     * Whether the model is thinking before it writes or picks a tool. Only the fact of it: its
     * thoughts stream faster than anyone can read, so the phone never keeps a word of them.
     */
    val isThinking: Boolean = false,
    /**
     * The agent's model is loading into memory before the turn can start (homelab#275): 10 to 55 s
     * with nothing else coming back. The hub says so up front; whatever it sends next ends it.
     */
    val isWakingUp: Boolean = false,
    /** The tool running right now, by its backend name. */
    val activeTool: String? = null,
    /** What the running tool is doing, when it is a write: a removal is never shown as an add. */
    val activeToolAction: ToolAction? = null,
    /** The answer being written, in the order it happened: its text, its thinking and its tools. */
    val parts: List<AnswerPart> = emptyList(),
    /**
     * Who is answering. Held on the state rather than read off the session, because a chat that
     * has not been created yet still has an agent to name — the hero greeting is drawn before
     * anything exists on the hub.
     */
    val agentName: String = "",
    val agentAvatar: String = "",
    val agentTagline: String = "",
    /**
     * Who a new chat could talk to instead, as `GET /agents` gives them: built-ins first, nothing
     * trashed or suspended. Only the picker reads it, and only before the first message.
     */
    val agents: List<AgentChoice> = emptyList(),
    /** The agent the first message will create the chat with. */
    val selectedAgentId: String? = null,
    /**
     * Why the list could not be fetched, or null when it was. The chosen agent, if there is one,
     * still answers — the picker says so in words and offers to ask again, rather than blocking the
     * chat. With no agent known, the new chat says it too, under the greeting.
     */
    val agentsProblem: AgentsProblem? = null,
    /**
     * Send was tapped while a card waits. Nothing was sent and nothing declined: the text stays in
     * the composer, and a line under it asks for the card to be answered first.
     */
    val holdingForCard: Boolean = false,
    /**
     * A write the member just made automatic by ticking its card, offered back with Undo after the
     * answer until the next message is sent.
     */
    val madeAutomatic: AutomaticWrite? = null,
    /** What the member asked for that didn't happen, said under the composer. */
    val problem: ChatProblem? = null,
    /**
     * The chat couldn't be read when it opened, so there is nothing of it to show: the screen says
     * why, with Try again, instead of a new chat's greeting. Null once it has been read, and for a
     * read that fails with the chat already on screen or locked.
     */
    val loadFailure: LoadFailure? = null,
    /**
     * Everything in the chat is secret and held back: it has messages and the hub withheld every
     * one, or reading it answered 423 (a hub that reads secret chats whole). The screen shows the
     * locked screen in their place, with no composer. A chat with anything ordinary in it is never
     * locked: its secret parts fold into bands among the rest.
     */
    val isLocked: Boolean = false,
    /** Where the chat was secret, in order; empty for a chat that never was. */
    val secretParts: List<SecretPart> = emptyList(),
    /**
     * A send in a chat with Secret Mode on that this phone holds no unlock for: the words stay in
     * the composer, and the screen opens the PIN pad once, then says so with `pinPadAsked`. The hub
     * is not asked; its 423 is only the fallback, for an unlock it let go that the phone still held.
     */
    val askingForPinToSend: Boolean = false,
    /** The ON pill was tapped and the sheet asks before Secret Mode turns off. */
    val askingToTurnOffSecret: Boolean = false,
    /** A new chat's pill was turned on before anything was said: the hub creates it secret. */
    val startsSecret: Boolean = false,
    /**
     * The first message is creating the chat on the hub. Send, the agent picker and the secret pill
     * wait until it exists or creation fails: the chat is made with what was set at the first tap.
     */
    val isStartingChat: Boolean = false,
    /**
     * The newest answer offers to make the whole chat secret. Only for the turn that brought it:
     * the next message, an answer to the card or leaving the chat ends it.
     */
    val secretOffer: SecretOffer? = null,
) {
    /**
     * Whether the composer will take a message.
     *
     * A send while the hub is working on this conversation answers 409, so the screen says so
     * rather than letting it fail. Not a dimmed control — the composer keeps its contrast and
     * changes what its placeholder says (design notes §2).
     *
     * Nor while the first message is still creating the chat: a second tap would create a second
     * chat (#22).
     */
    val canSend: Boolean
        get() =
            !isStartingChat &&
                when (turnState) {
                    TurnState.Streaming, TurnState.Reconnecting, TurnState.StillWorking -> false

                    // Send still answers while a card waits, by holding the message and saying why.
                    TurnState.Idle, TurnState.Failed, TurnState.AwaitingApproval -> true
                }

    /** Whether the chat is secret now, or a new one will start secret. */
    val isSecret: Boolean
        get() = session?.isSecret ?: startsSecret

    /** The cards the newest answer is waiting on, in the order the agent asked. */
    val pendingProposals: List<AnswerPart.Proposal>
        get() =
            if (turnState != TurnState.AwaitingApproval) {
                emptyList()
            } else {
                messages
                    .lastOrNull { it.role == MessageRole.ASSISTANT }
                    ?.parts
                    .orEmpty()
                    .filterIsInstance<AnswerPart.Proposal>()
                    .filter { it.status == ProposalStatus.Pending }
            }

    /**
     * Waiting on a turn that has said nothing at all yet: no word, no thought, no tool.
     *
     * The only wait worth calling slow. A model visibly thinking or using a tool is not slow, it is
     * busy, and saying otherwise would be untrue. Nor is an agent waking up: the hub said why it
     * waits, and the screen says so instead (homelab#275).
     */
    val isSilent: Boolean
        get() =
            turnState == TurnState.Streaming &&
                streamingMessage.isNullOrEmpty() &&
                !isThinking &&
                !isWakingUp &&
                activeTool == null &&
                parts.isEmpty()

    /**
     * A live turn with nothing on screen saying it is still going: no words yet, the model
     * thinking, or a tool just finished and the next words not here.
     *
     * The dots used to show only before the first word, so once an answer had begun, a tool
     * finishing or the model stopping to think left it looking finished. Words arriving say it
     * themselves, and a running tool has its own chip.
     */
    val isWaitingForWords: Boolean
        get() =
            turnState == TurnState.Streaming &&
                activeTool == null &&
                (streamingMessage.isNullOrEmpty() || isThinking || endsOnAStep)

    /** The answer so far stops on a step rather than on words. No parts at all is not a step. */
    private val endsOnAStep: Boolean
        get() = parts.isNotEmpty() && parts.last() !is AnswerPart.Text

    /** A conversation nobody has spoken in yet: the hero greeting rather than a transcript. */
    val isNew: Boolean
        get() = messages.isEmpty() && streamingMessage == null

    /**
     * Whether the agent can still be changed: a chat is bound to one agent for its life, so only
     * until the first message creates it on the hub. Not while it is being created either: the chat
     * is made with the agent chosen at the first tap.
     */
    val canChangeAgent: Boolean
        get() = isNew && session == null && !isStartingChat

    /** The newest answer already on screen, which a recovery must not mistake for a new one. */
    val lastAssistantMessageId: String?
        get() = messages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id
}
