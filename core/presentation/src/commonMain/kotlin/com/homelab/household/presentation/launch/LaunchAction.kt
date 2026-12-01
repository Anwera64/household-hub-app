package com.homelab.household.presentation.launch

/** What the member taps on launch's offline screen. [LaunchViewModel.onAction] handles each. */
sealed interface LaunchAction {
    /** Try again: ask the hub now, and stop counting down. */
    data object Retry : LaunchAction

    data object OpenTailscale : LaunchAction

    /** With local network access off and the phone no longer asking: the app's page in Settings. */
    data object OpenSettings : LaunchAction

    /** With local network access off, on Android while the phone can still ask. */
    data object TurnOn : LaunchAction
}
