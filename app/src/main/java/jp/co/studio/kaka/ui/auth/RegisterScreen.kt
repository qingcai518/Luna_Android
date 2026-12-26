package jp.co.studio.kaka.ui.auth

import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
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
fun RegisterScreen(
    onRegisterSucceeded: () -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: RegisterViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.registerSucceeded) {
        if (uiState.registerSucceeded) {
            Toast.makeText(context, R.string.register_success, Toast.LENGTH_SHORT).show()
            onRegisterSucceeded()
        }
    }

    RegisterContent(
        uiState = uiState,
        onUsernameChange = viewModel::onUsernameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
        onRegister = viewModel::register,
        onNavigateBack = onNavigateBack,
    )
}

@Composable
internal fun RegisterContent(
    uiState: RegisterUiState,
    onUsernameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onRegister: () -> Unit,
    onNavigateBack: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val submit = {
        if (uiState.isSubmitEnabled) {
            focusManager.clearFocus()
            onRegister()
        }
    }
    AuthScaffold(title = stringResource(R.string.register_title), subtitle = stringResource(R.string.register_tagline)) {
        AuthField(
            value = uiState.username,
            onValueChange = onUsernameChange,
            label = stringResource(R.string.login_username),
            icon = Icons.Outlined.Person,
            contentType = ContentType.NewUsername,
            enabled = !uiState.isLoading,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
        )
        Spacer(modifier = Modifier.height(12.dp))
        AuthField(
            value = uiState.email,
            onValueChange = onEmailChange,
            label = stringResource(R.string.register_email),
            icon = Icons.Outlined.Email,
            contentType = ContentType.EmailAddress,
            enabled = !uiState.isLoading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )
        Spacer(modifier = Modifier.height(12.dp))
        AuthField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            label = stringResource(R.string.login_password),
            icon = Icons.Outlined.Lock,
            contentType = ContentType.NewPassword,
            enabled = !uiState.isLoading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
            isPassword = true,
        )
        Spacer(modifier = Modifier.height(12.dp))
        AuthField(
            value = uiState.confirmPassword,
            onValueChange = onConfirmPasswordChange,
            label = stringResource(R.string.register_confirm_password),
            icon = Icons.Outlined.Lock,
            contentType = ContentType.NewPassword,
            enabled = !uiState.isLoading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { submit() }),
            isPassword = true,
        )
        AuthError(uiState.errorMessage)
        AuthSubmitButton(stringResource(R.string.register_button), uiState.isSubmitEnabled, uiState.isLoading, onClick = submit)
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onNavigateBack, enabled = !uiState.isLoading) {
            Text(stringResource(R.string.register_go_login), fontSize = 16.sp)
        }
    }
}
