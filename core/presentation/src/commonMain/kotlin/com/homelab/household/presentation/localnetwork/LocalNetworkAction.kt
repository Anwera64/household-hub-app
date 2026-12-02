package com.homelab.household.presentation.localnetwork

/** What the member taps on the local network explanation and on the cover saying access is off. */
sealed interface LocalNetworkAction {
    /** Continue, on the explanation: the phone's own question comes next. */
    data object Continue : LocalNetworkAction

    /** The cover's Open settings. */
    data object OpenSettings : LocalNetworkAction

    /** The cover's Turn it on, on Android while the phone can still ask. */
    data object TurnOn : LocalNetworkAction

    data object NotNow : LocalNetworkAction

    data object DontAskAgain : LocalNetworkAction
}
