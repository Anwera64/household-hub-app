package com.homelab.household.presentation.household

import com.homelab.household.domain.model.User

/** Someone who lives here, as the screens over the household's calendars draw them. */
data class HouseholdPerson(
    val id: String,
    val name: String,
    val avatarColor: String,
    val isYou: Boolean = false,
)

internal fun User.toPerson(you: User?) =
    HouseholdPerson(id = id, name = fullName, avatarColor = avatarColor ?: DEFAULT_COLOUR, isYou = id == you?.id)

/** The default colour a member wears when the hub does not say. */
private const val DEFAULT_COLOUR = "#3C6E4E"
