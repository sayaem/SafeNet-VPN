package com.example.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.prefs.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface OnboardingUiState {
    data class Active(val currentPage: Int = 0) : OnboardingUiState
}

sealed interface OnboardingEvent {
    data class PageChanged(val page: Int) : OnboardingEvent
    data object CompleteOnboarding : OnboardingEvent
}

sealed interface OnboardingEffect {
    data object NavigateHome : OnboardingEffect
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<OnboardingUiState>(OnboardingUiState.Active())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<OnboardingEffect>()
    val effect: SharedFlow<OnboardingEffect> = _effect.asSharedFlow()

    fun onEvent(event: OnboardingEvent) {
        when (event) {
            is OnboardingEvent.PageChanged -> {
                _uiState.value = OnboardingUiState.Active(event.page)
            }
            OnboardingEvent.CompleteOnboarding -> viewModelScope.launch {
                preferencesRepository.setOnboardingCompleted(true)
                _effect.emit(OnboardingEffect.NavigateHome)
            }
        }
    }
}
