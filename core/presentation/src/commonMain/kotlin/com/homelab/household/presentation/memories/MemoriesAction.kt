package com.homelab.household.presentation.memories

/** What the member does on the memory page. [MemoriesViewModel.onAction] handles each. */
sealed interface MemoriesAction {
    data object Back : MemoriesAction

    /** Yours or Household picked. */
    data class SelectTab(
        val tab: MemoryTab,
    ) : MemoriesAction

    /** The band counting changes to check and facts not saved yet. */
    data object ChangesToCheck : MemoriesAction

    /** ✕ on a memory. */
    data class Remove(
        val memoryId: String,
    ) : MemoriesAction

    /** Undo on a removed row. */
    data class Undo(
        val memoryId: String,
    ) : MemoriesAction

    /** ✕ on a card waiting on someone else's memory. */
    data class Withdraw(
        val changeId: String,
    ) : MemoriesAction

    /** Undo on a withdrawn card. */
    data class UndoWithdraw(
        val changeId: String,
    ) : MemoriesAction

    /** Try again when the page didn't load. */
    data object Retry : MemoriesAction
}
