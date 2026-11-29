package com.homelab.household.presentation.chatsession

import com.homelab.household.domain.model.EventTime
import com.homelab.household.presentation.memories.LocalEventTime
import com.homelab.household.presentation.memories.MemoryAge
import kotlin.time.Instant

/** The times a Remember or Forget card says, on this phone's own clock. */
interface CardTimes {
    /** When a stored memory on a card was noted, in the phone's own days, as the memory page says it. */
    fun memoryAge(at: Instant): MemoryAge?

    /** The day and time a card's event memory adds to its title (memory spec §7). */
    fun eventTime(event: EventTime): LocalEventTime?

    /** No clock: the cards leave the times out, as previews draw them. */
    data object None : CardTimes {
        override fun memoryAge(at: Instant): MemoryAge? = null

        override fun eventTime(event: EventTime): LocalEventTime? = null
    }
}
