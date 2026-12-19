package com.homelab.household.domain.model

/**
 * One calendar of the member's account, whether agents read it, and whether it is [shared] with the
 * household. Only a calendar that is read can be shared; every calendar starts private.
 */
data class CalendarSource(
    val key: String,
    val name: String,
    val writable: Boolean,
    val picked: Boolean,
    val shared: Boolean = false,
)
