package com.homelab.household.presentation.launch

/**
 * What launch has the screen do, once each: where it sends the user once the hub has answered, and
 * what only the phone can do. A hub that can't be read sends nothing by itself: the user stays on
 * launch with something to retry.
 *
 * There is no way home from here — a phone still signed in never opens on launch.
 */
sealed interface LaunchEvent {
    data object GoToSignIn : LaunchEvent

    data object GoToFirstRun : LaunchEvent

    data object OpenTailscale : LaunchEvent

    /** The app's own page in the phone's Settings. */
    data object OpenSettings : LaunchEvent

    /** The phone's own question about local network access, answered in [LaunchViewModel.localNetworkAnswered]. */
    data object AskForLocalNetwork : LaunchEvent
}
