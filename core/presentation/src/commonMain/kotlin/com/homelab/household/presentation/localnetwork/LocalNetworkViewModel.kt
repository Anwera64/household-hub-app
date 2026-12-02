package com.homelab.household.presentation.localnetwork

import androidx.lifecycle.ViewModel
import com.homelab.household.domain.localnetwork.LocalNetworkGate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The taps on the local network screens, told to the [gate]. What only the phone can do goes out as
 * a [LocalNetworkPhoneEvent]; the phone's answer comes back through [phoneAnswered].
 *
 * The screen's state, and what the app does on its own (start, resume, Back), stay with the gate.
 */
class LocalNetworkViewModel(
    private val gate: LocalNetworkGate,
) : ViewModel() {
    private val _events = Channel<LocalNetworkPhoneEvent>(Channel.BUFFERED)

    /** What the phone has to do, once each. */
    val events: Flow<LocalNetworkPhoneEvent> = _events.receiveAsFlow()

    fun onAction(action: LocalNetworkAction) {
        when (action) {
            // The phone's own question shows over the explanation, which goes once it is answered.
            LocalNetworkAction.Continue -> {
                _events.trySend(LocalNetworkPhoneEvent.Ask(afterExplanation = true))
            }

            LocalNetworkAction.TurnOn -> {
                _events.trySend(LocalNetworkPhoneEvent.Ask(afterExplanation = false))
            }

            // Told before Settings opens: only the return from there shows Checking, then Still off.
            LocalNetworkAction.OpenSettings -> {
                gate.onOpenSettings()
                _events.trySend(LocalNetworkPhoneEvent.OpenSettings)
            }

            LocalNetworkAction.NotNow -> {
                gate.onNotNow()
            }

            LocalNetworkAction.DontAskAgain -> {
                gate.onDontAskAgain()
            }
        }
    }

    /** The member answered the phone's own question, asked for [LocalNetworkPhoneEvent.Ask]. */
    fun phoneAnswered(
        afterExplanation: Boolean,
        granted: Boolean,
    ) {
        if (afterExplanation) gate.onContinue()
        gate.onSystemPromptAnswered(granted)
    }
}
