package com.homelab.household.presentation.chatsession

/**
 * Something the member asked for that didn't happen, said under the composer.
 *
 * The screen says it in words of its own rather than the exception's message, which named the
 * hub's host and read as a crash. [unreachable] is a hub that couldn't be reached at all; anything
 * else failed on the way. A question that never reached the hub is not one of these: its bubble's
 * "Not sent · Retry" says so.
 */
sealed interface ChatProblem {
    val unreachable: Boolean

    /** The first message couldn't create the chat. The words stay in the composer. */
    data class StartChat(
        override val unreachable: Boolean,
    ) : ChatProblem

    /** Try again under a failed answer didn't get the answer asked for again. */
    data class RetryAnswer(
        override val unreachable: Boolean,
    ) : ChatProblem

    /** Undo on "Adding events is now automatic" didn't undo it. */
    data class UndoAutomatic(
        override val unreachable: Boolean,
    ) : ChatProblem

    /** Secret Mode didn't turn on or off. */
    data class ToggleSecret(
        override val unreachable: Boolean,
    ) : ChatProblem

    /** A chat already on screen couldn't be read again. */
    data class Reload(
        override val unreachable: Boolean,
    ) : ChatProblem
}
