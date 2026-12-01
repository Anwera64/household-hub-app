package com.homelab.household.presentation.whenagentsact

import com.homelab.household.domain.model.ToolAction

/** What the member does on "When agents act". [WhenAgentsActViewModel.onAction] handles each. */
sealed interface WhenAgentsActAction {
    data object Back : WhenAgentsActAction

    /** A write's switch, turned to [automatic]. */
    data class Toggle(
        val tool: String,
        val action: ToolAction,
        val automatic: Boolean,
    ) : WhenAgentsActAction

    /** "Try again" when the hub didn't answer. */
    data object Retry : WhenAgentsActAction
}
