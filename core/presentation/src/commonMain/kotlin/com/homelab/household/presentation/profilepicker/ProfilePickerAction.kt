package com.homelab.household.presentation.profilepicker

import com.homelab.household.domain.model.Member

/** What the person does on "Who's here?". [ProfilePickerViewModel.onAction] handles each. */
sealed interface ProfilePickerAction {
    /** A face was tapped: that member signs in next. */
    data class SelectMember(
        val member: Member,
    ) : ProfilePickerAction

    /** "Try again" after the hub didn't answer. */
    data object Retry : ProfilePickerAction

    /** A new member has an invite code to enter instead. */
    data object InviteCode : ProfilePickerAction
}
