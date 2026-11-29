package com.homelab.household.presentation.memories

import com.homelab.household.domain.model.HeldFactAnswer
import com.homelab.household.domain.model.ProposalAnswer

/** What the member does in "Remembered from this chat". [LookedOverViewModel.onAction] handles each. */
sealed interface LookedOverAction {
    data class Answer(
        val changeId: String,
        val answer: ProposalAnswer,
    ) : LookedOverAction

    data class Undo(
        val changeId: String,
    ) : LookedOverAction

    /** ✕ on a remembered memory. */
    data class Remove(
        val memoryId: String,
    ) : LookedOverAction

    /** Undo on a memory just removed. */
    data class Restore(
        val memoryId: String,
    ) : LookedOverAction

    /** Try again after the sheet failed to load. */
    data object Retry : LookedOverAction

    /** "All memories", under everything. */
    data object AllMemories : LookedOverAction

    /** An answer on a fact not saved yet. */
    data class HeldAnswer(
        val heldId: String,
        val answer: HeldFactAnswer,
    ) : LookedOverAction

    data class HeldUndo(
        val heldId: String,
    ) : LookedOverAction
}
