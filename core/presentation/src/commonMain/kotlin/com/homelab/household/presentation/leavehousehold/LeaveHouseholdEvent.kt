package com.homelab.household.presentation.leavehousehold

/** The ways out of the leave screen. The screen turns each into navigation. */
sealed interface LeaveHouseholdEvent {
    /** Back, or Cancel: nothing was changed. */
    data object Back : LeaveHouseholdEvent

    /** The account is gone. */
    data object Left : LeaveHouseholdEvent
}
