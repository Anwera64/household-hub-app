package com.homelab.household.presentation.profilepicker

import com.homelab.household.domain.model.Member

/** Where the picker sends the user: to the PIN pad of the face they tapped, or to enter an invite code. */
sealed interface ProfilePickerEvent {
    data class GoToPin(
        val member: Member,
    ) : ProfilePickerEvent

    data object InviteCode : ProfilePickerEvent
}
