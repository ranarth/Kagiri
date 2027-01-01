package ranarth.kagiri.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

sealed interface StartupState {
    data object Loading : StartupState
    data object Ready : StartupState
    data class Failed(val cause: Throwable) : StartupState
}

class AppBootstrapState {
    private val _state = MutableStateFlow<StartupState>(StartupState.Loading)
    val state: StateFlow<StartupState> = _state.asStateFlow()

    fun markReady() {
        _state.value = StartupState.Ready
    }

    fun markFailed(cause: Throwable) {
        _state.value = StartupState.Failed(cause)
    }

    suspend fun awaitReady(): StartupState =
        state.first { it !is StartupState.Loading }
}
