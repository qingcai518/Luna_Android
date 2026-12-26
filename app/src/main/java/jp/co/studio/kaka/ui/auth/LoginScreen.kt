package jp.co.studio.kaka.ui.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.co.studio.kaka.R

@Composable
fun LoginScreen(
    onNavigateToRegister: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LoginContent(
        uiState = uiState,
        onUsernameChange = viewModel::onUsernameChange,
        onPasswordChange = viewModel::onPasswordChange,
        onLogin = viewModel::login,
        onNavigateToRegister = onNavigateToRegister,
    )
}

@Composable
internal fun LoginContent(
    uiState: LoginUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onNavigateToRegister: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val submit = {
        if (uiState.isSubmitEnabled) {
            focusManager.clearFocus()
            onLogin()
        }
    }
    AuthScaffold(title = stringResource(R.string.app_name), subtitle = stringResource(R.string.login_tagline)) {
        AuthField(
            value = uiState.username,
            onValueChange = onUsernameChange,
            label = stringResource(R.string.login_username),
            icon = Icons.Outlined.Person,
            contentType = ContentType.Username,
            enabled = !uiState.isLoading,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
        )
        Spacer(modifier = Modifier.height(12.dp))
        AuthField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            label = stringResource(R.string.login_password),
            icon = Icons.Outlined.Lock,
            contentType = ContentType.Password,
            enabled = !uiState.isLoading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { submit() }),
            isPassword = true,
        )
        AuthError(uiState.errorMessage)
        AuthSubmitButton(stringResource(R.string.login_button), uiState.isSubmitEnabled, uiState.isLoading, onClick = submit)
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onNavigateToRegister, enabled = !uiState.isLoading) {
            Text(stringResource(R.string.login_go_register), fontSize = 16.sp)
        }
    }
}
