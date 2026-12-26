package jp.co.studio.kaka.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import jp.co.studio.kaka.R
import jp.co.studio.kaka.domain.repository.AuthRepository
import jp.co.studio.kaka.util.ApiResult
import jp.co.studio.kaka.util.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onUsernameChange(value: String) = _uiState.update { it.copy(username = value, errorMessage = null) }
    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, errorMessage = null) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, errorMessage = null) }
    fun onConfirmPasswordChange(value: String) = _uiState.update { it.copy(confirmPassword = value, errorMessage = null) }

    fun register() {
        val state = _uiState.value
        if (!state.isSubmitEnabled) return
        val email = state.email.trim()
        val invalid = when {
            !EMAIL.matches(email) -> R.string.register_error_email
            state.password != state.confirmPassword -> R.string.register_error_mismatch
            else -> null
        }
        if (invalid != null) {
            _uiState.update { it.copy(errorMessage = UiText.Resource(invalid)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            // Backend register endpoint returns no tokens/user - caller must log in separately afterwards.
            when (val result = authRepository.register(state.username.trim(), state.password, email)) {
                is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, registerSucceeded = true) }
                is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = UiText.Dynamic(result.message)) }
                is ApiResult.NetworkError -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = UiText.Resource(R.string.error_network))
                }
            }
        }
    }

    private companion object {
        // 和 iOS 的校验一致
        val EMAIL = Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""")
    }
}
