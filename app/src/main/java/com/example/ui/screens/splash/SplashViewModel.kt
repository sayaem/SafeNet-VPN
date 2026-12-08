package com.example.ui.screens.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.prefs.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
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
    data object Loading : SplashUiState
    data object Ready : SplashUiState
}

sealed interface SplashEvent {
    data object CheckDestination : SplashEvent
}

sealed interface SplashEffect {
    data object NavigateToOnboarding : SplashEffect
    data object NavigateToHome : SplashEffect
}

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<SplashUiState>(SplashUiState.Loading)
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<SplashEffect>()
    val effect: SharedFlow<SplashEffect> = _effect.asSharedFlow()

    init {
        onEvent(SplashEvent.CheckDestination)
    }

    fun onEvent(event: SplashEvent) {
        when (event) {
            SplashEvent.CheckDestination -> viewModelScope.launch {
                val prefs = preferencesRepository.preferencesFlow.first()
                delay(1500L)
                _uiState.value = SplashUiState.Ready
                if (prefs.onboardingCompleted) {
                    _effect.emit(SplashEffect.NavigateToHome)
                } else {
                    _effect.emit(SplashEffect.NavigateToOnboarding)
                }
            }
        }
    }
}
