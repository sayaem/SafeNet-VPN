package com.example.ui.screens.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.prefs.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SplashUiState {
    data object Showing : SplashUiState
    data object Exiting : SplashUiState
}

sealed interface SplashEvent {
    data object Start : SplashEvent
}

sealed interface SplashEffect {
    data object NavigateToOnboarding : SplashEffect
    data object NavigateToHome : SplashEffect
}

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<SplashUiState>(SplashUiState.Showing)
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<SplashEffect>()
    val effect: SharedFlow<SplashEffect> = _effect.asSharedFlow()

    init {
        onEvent(SplashEvent.Start)
    }

    fun onEvent(event: SplashEvent) {
        when (event) {
            SplashEvent.Start -> viewModelScope.launch {
                val prefsDeferred = async { preferencesRepository.preferencesFlow.first() }
                // Minimum 1.4s sleek splash animation before 250ms exit fade
                delay(1400L)
                val prefs = prefsDeferred.await()
                _uiState.value = SplashUiState.Exiting
                delay(250L)
                if (prefs.onboardingCompleted) {
                    _effect.emit(SplashEffect.NavigateToHome)
                } else {
                    _effect.emit(SplashEffect.NavigateToOnboarding)
                }
            }
        }
    }
}
