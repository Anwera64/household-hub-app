package com.homelab.household.presentation.localnetwork

/**
 * What only the phone can do, once each: the screen does it and hands any answer back. Not the
 * gate's own `LocalNetworkEvent`, which is the snackbars.
 */
sealed interface LocalNetworkPhoneEvent {
    /**
     * Show the phone's own question, then hand the answer to [LocalNetworkViewModel.phoneAnswered].
     * [afterExplanation]: asked from the explanation's Continue rather than the cover's Turn it on.
     */
    data class Ask(
        val afterExplanation: Boolean,
    ) : LocalNetworkPhoneEvent

    /** The app's own page in the phone's Settings. */
    data object OpenSettings : LocalNetworkPhoneEvent
}
