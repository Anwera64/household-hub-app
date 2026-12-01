package com.homelab.household.presentation.launch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homelab.household.domain.exception.NotFoundException
import com.homelab.household.domain.exception.ServerOfflineException
import com.homelab.household.domain.exception.UnexpectedContentTypeException
import com.homelab.household.domain.exception.UpstreamGatewayException
import com.homelab.household.domain.localnetwork.LocalNetworkStatus
import com.homelab.household.domain.usecase.CheckAuthStatusUseCase
import com.homelab.household.domain.usecase.GetHubHostUseCase
import com.homelab.household.domain.usecase.GetLocalNetworkStatusUseCase
import com.homelab.household.domain.util.runCatchingSafe
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LaunchViewModel(
    private val checkAuthStatusUseCase: CheckAuthStatusUseCase,
    private val getHubHostUseCase: GetHubHostUseCase,
    private val getLocalNetworkStatus: GetLocalNetworkStatusUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LaunchUiState(hubAddress = getHubHostUseCase()))
    val uiState: StateFlow<LaunchUiState> = _uiState.asStateFlow()

    private val _events = Channel<LaunchEvent>(Channel.BUFFERED)
    val events: Flow<LaunchEvent> = _events.receiveAsFlow()

    private var autoRetry: Job? = null

    init {
        checkHub()
    }

    fun onAction(action: LaunchAction) {
        when (action) {
            LaunchAction.Retry -> checkHub()
            LaunchAction.OpenTailscale -> send(LaunchEvent.OpenTailscale)
            LaunchAction.OpenSettings -> send(LaunchEvent.OpenSettings)
            LaunchAction.TurnOn -> send(LaunchEvent.AskForLocalNetwork)
        }
    }

    /** Back on launch, from Settings perhaps: with access off, ask again now rather than when the countdown ends. */
    fun onResumed() {
        if ((_uiState.value.status as? HubStatus.Unavailable)?.reason == HubFailure.LocalNetworkOff) checkHub()
    }

    /** The phone's answer to [LaunchEvent.AskForLocalNetwork]: access granted asks the hub again now. */
    fun localNetworkAnswered(granted: Boolean) {
        if (granted) checkHub()
    }

    private fun send(event: LaunchEvent) {
        viewModelScope.launch { _events.send(event) }
    }

    /** Also the "Try again" of the offline screen, which cancels the countdown to asking by itself. */
    private fun checkHub() {
        autoRetry?.cancel()
        autoRetry = null
        _uiState.update { it.copy(status = HubStatus.Checking, retryInSeconds = null) }

        viewModelScope.launch {
            runCatchingSafe { checkAuthStatusUseCase() }
                .onSuccess { authStatus ->
                    _events.send(if (authStatus.isInitialized) LaunchEvent.GoToSignIn else LaunchEvent.GoToFirstRun)
                }.onFailure { error ->
                    _uiState.update { it.copy(status = HubStatus.Unavailable(whyUnavailable(error))) }
                    countDownToAskingAgain()
                }
        }
    }

    private suspend fun whyUnavailable(error: Throwable): HubFailure =
        when (error) {
            is ServerOfflineException -> if (localNetworkOff()) HubFailure.LocalNetworkOff else HubFailure.NoRoute
            is NotFoundException -> HubFailure.AddressNotFound
            is UpstreamGatewayException -> HubFailure.Upstream(error.statusCode)
            is UnexpectedContentTypeException -> HubFailure.NotJson(error.contentType)
            else -> HubFailure.Unknown
        }

    /** Whether the phone itself blocks the hub at home. A phone that can't say makes no claim. */
    private suspend fun localNetworkOff(): Boolean =
        runCatchingSafe { getLocalNetworkStatus() }.getOrNull() == LocalNetworkStatus.Off

    private fun countDownToAskingAgain() {
        autoRetry =
            viewModelScope.launch {
                for (left in AUTO_RETRY_SECONDS downTo 1) {
                    _uiState.update { it.copy(retryInSeconds = left) }
                    delay(1_000)
                }
                autoRetry = null
                checkHub()
            }
    }

    private companion object {
        const val AUTO_RETRY_SECONDS = 10
    }
}
