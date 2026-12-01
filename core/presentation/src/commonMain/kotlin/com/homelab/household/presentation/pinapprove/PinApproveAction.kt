package com.homelab.household.presentation.pinapprove

/** What the member does while vouching for a housemate. [PinApproveViewModel.onAction] handles each. */
sealed interface PinApproveAction {
    /** The digits in your own PIN field changed. */
    data class PinChanged(
        val pin: String,
    ) : PinApproveAction

    /** Generate: check your PIN and make the code to read out. */
    data object Approve : PinApproveAction

    /** Back in the header, or Cancel. */
    data object Back : PinApproveAction
}
