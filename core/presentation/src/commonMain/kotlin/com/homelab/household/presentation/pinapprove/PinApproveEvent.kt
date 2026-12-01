package com.homelab.household.presentation.pinapprove

/** The ways out of vouching. The screen turns each into navigation. */
sealed interface PinApproveEvent {
    data object Back : PinApproveEvent
}
