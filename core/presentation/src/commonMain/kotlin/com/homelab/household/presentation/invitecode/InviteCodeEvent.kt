package com.homelab.household.presentation.invitecode

import com.homelab.household.domain.model.InvitePreview

/** The ways out of the invite-code screen. The screen turns each into navigation. */
sealed interface InviteCodeEvent {
    /** The hub recognised the code. */
    data class GoToJoin(
        val preview: InvitePreview,
        val code: String,
    ) : InviteCodeEvent

    data object Back : InviteCodeEvent
}
