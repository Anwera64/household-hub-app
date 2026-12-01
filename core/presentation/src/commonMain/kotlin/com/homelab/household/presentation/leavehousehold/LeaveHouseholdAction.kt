package com.homelab.household.presentation.leavehousehold

/** What the member does on the leave screen. [LeaveHouseholdViewModel.onAction] handles each. */
sealed interface LeaveHouseholdAction {
    /** The PIN field changed. */
    data class PinChanged(
        val pin: String,
    ) : LeaveHouseholdAction

    /** The destructive button. It is never disabled, so tapping it early says what is missing. */
    data object Leave : LeaveHouseholdAction

    /** The top bar's back arrow, or Cancel. */
    data object Back : LeaveHouseholdAction
}
