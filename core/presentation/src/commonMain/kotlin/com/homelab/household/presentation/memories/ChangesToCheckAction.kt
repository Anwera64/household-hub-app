package com.homelab.household.presentation.memories

import com.homelab.household.domain.model.HeldFactAnswer
import com.homelab.household.domain.model.ProposalAnswer

/** What the member does on Changes to check. [ChangesToCheckViewModel.onAction] handles each. */
sealed interface ChangesToCheckAction {
    /** ← in the top bar. */
    data object Back : ChangesToCheckAction

    /** An answer on a change. */
    data class Answer(
        val changeId: String,
        val answer: ProposalAnswer,
    ) : ChangesToCheckAction

    /** Undo on an answered change. */
    data class Undo(
        val changeId: String,
    ) : ChangesToCheckAction

    /** Try again after the page failed to load. */
    data object Retry : ChangesToCheckAction

    /** An answer on a fact not saved yet. */
    data class HeldAnswer(
        val heldId: String,
        val answer: HeldFactAnswer,
    ) : ChangesToCheckAction

    /** Undo on an answered fact not saved yet. */
    data class HeldUndo(
        val heldId: String,
    ) : ChangesToCheckAction
}
