package com.homelab.household.domain.usecase

import com.homelab.household.domain.model.EventDate
import com.homelab.household.domain.model.HouseholdEvents

/** The household's events on [firstDay][invoke] and the six days after it, by the phone's own days. */
fun interface GetHouseholdWeekUseCase {
    suspend operator fun invoke(firstDay: EventDate): HouseholdEvents
}
