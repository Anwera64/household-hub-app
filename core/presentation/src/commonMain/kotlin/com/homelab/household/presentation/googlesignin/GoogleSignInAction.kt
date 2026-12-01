package com.homelab.household.presentation.googlesignin

/** What the member does while signing in with Google. [GoogleCalendarSignInViewModel.onAction] handles each. */
sealed interface GoogleSignInAction {
    /** The sign-in button: ask the hub for Google's page. */
    data object SignIn : GoogleSignInAction

    /** The browser came back to [address], or to null when it was closed before the hub answered. */
    data class BrowserReturned(
        val address: String?,
    ) : GoogleSignInAction

    data object Back : GoogleSignInAction
}
