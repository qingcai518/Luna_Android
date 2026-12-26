package jp.co.studio.kaka.ui.auth

import jp.co.studio.kaka.util.UiText

data class RegisterUiState(
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null,
    val registerSucceeded: Boolean = false,
) {
    /** 只要求都填了；格式不对时提交后再提示原因，不能只是灰着按钮不说为什么。 */
    val isSubmitEnabled: Boolean
        get() = username.isNotBlank() &&
            email.isNotBlank() &&
            password.isNotBlank() &&
            confirmPassword.isNotBlank() &&
            !isLoading
}
