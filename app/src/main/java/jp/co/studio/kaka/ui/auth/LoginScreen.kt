package jp.co.studio.kaka.ui.auth

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.co.studio.kaka.R
import jp.co.studio.kaka.ui.theme.LocalHeroColors
import jp.co.studio.kaka.ui.theme.isDark

@Composable
fun LoginScreen(
    onNavigateToRegister: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LightStatusBarIcons()
    LoginContent(
        uiState = uiState,
        onUsernameChange = viewModel::onUsernameChange,
        onPasswordChange = viewModel::onPasswordChange,
        onLogin = viewModel::login,
        onNavigateToRegister = onNavigateToRegister,
    )
}

/** 品牌区始终是深色，浅色主题下也要用白色的状态栏图标；离开登录页时恢复成跟随主题。 */
@Composable
private fun LightStatusBarIcons() {
    val window = (LocalContext.current as? Activity)?.window ?: return
    val isDark = MaterialTheme.colorScheme.isDark
    DisposableEffect(window, isDark) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        onDispose { controller.isAppearanceLightStatusBars = !isDark }
    }
}

/**
 * 上半部分是深色的品牌区（颜色和首页主角卡一致，浅色主题下也是深色），
 * 下半部分是表单面板，让输入框和登录按钮落在拇指容易够到的位置。和 iOS 登录页同一套设计。
 */
@Composable
internal fun LoginContent(
    uiState: LoginUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onNavigateToRegister: () -> Unit,
) {
    val hero = LocalHeroColors.current
    Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(hero.top, hero.bottom)))) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 80.dp, y = (-80).dp)
                .size(320.dp)
                .background(Brush.radialGradient(listOf(hero.accent.copy(alpha = 0.35f), Color.Transparent)), CircleShape),
        )
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Brand(modifier = Modifier.weight(1f).fillMaxWidth())
            LoginForm(uiState, onUsernameChange, onPasswordChange, onLogin, onNavigateToRegister)
        }
    }
}

@Composable
private fun Brand(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        // 键盘弹出、横屏时品牌区会变矮：先收起标志，再矮就整个不显示，避免被面板截断
        if (maxHeight < 96.dp) return@BoxWithConstraints
        val showMark = maxHeight >= 200.dp
        Column(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showMark) {
                val accent = LocalHeroColors.current.accent
                Icon(
                    painter = rememberVectorPainter(remember(accent) { lunaMark(accent) }),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(88.dp),
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
            Text(
                text = stringResource(R.string.app_name),
                color = Color.White,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.login_tagline),
                color = Color.White.copy(alpha = 0.74f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun LoginForm(
    uiState: LoginUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onNavigateToRegister: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val submit = {
        if (uiState.isSubmitEnabled) {
            focusManager.clearFocus()
            onLogin()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 488.dp)
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LoginField(
                value = uiState.username,
                onValueChange = onUsernameChange,
                label = stringResource(R.string.login_username),
                icon = Icons.Outlined.Person,
                contentType = ContentType.Username,
                enabled = !uiState.isLoading,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
            )
            Spacer(modifier = Modifier.height(12.dp))
            LoginField(
                value = uiState.password,
                onValueChange = onPasswordChange,
                label = stringResource(R.string.login_password),
                icon = Icons.Outlined.Lock,
                contentType = ContentType.Password,
                enabled = !uiState.isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { submit() }),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(
                                if (showPassword) R.string.login_hide_password else R.string.login_show_password,
                            ),
                        )
                    }
                },
            )
            uiState.errorMessage?.let { message ->
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = message.asString(),
                    // LunaRed 在浅色底上对比度不够，按明暗分别取色（都 ≥ 4.5:1，和 iOS 一致）
                    color = if (MaterialTheme.colorScheme.isDark) Color(0xFFFF8A8A) else Color(0xFFB3261E),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(modifier = Modifier.height(if (uiState.errorMessage == null) 24.dp else 16.dp))
            LoginButton(uiState = uiState, onClick = submit)
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onNavigateToRegister, enabled = !uiState.isLoading) {
                Text(stringResource(R.string.login_go_register), fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun LoginButton(uiState: LoginUiState, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = uiState.isSubmitEnabled,
        shape = RoundedCornerShape(16.dp),
        // 登录中按钮不可点，但保持实心外观
        colors = if (uiState.isLoading) {
            ButtonDefaults.buttonColors(disabledContainerColor = colors.primary, disabledContentColor = colors.onPrimary)
        } else {
            ButtonDefaults.buttonColors()
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(color = colors.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Text(stringResource(R.string.login_button), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LoginField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    contentType: ContentType,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    var focused by remember { mutableStateOf(false) }
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = trailingIcon,
        singleLine = true,
        enabled = enabled,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = shape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainer,
            unfocusedContainerColor = colors.surfaceContainer,
            disabledContainerColor = colors.surfaceContainer,
            focusedLeadingIconColor = colors.primary,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .border(1.5.dp, if (focused) colors.primary else Color.Transparent, shape)
            // 声明用途，密码管理器才能自动填充
            .semantics { this.contentType = contentType },
    )
}

/** Luna 标志：月牙 + 声波，和 iOS 的 LunaMarkView 是同一个图形。声波是白色，只能放在深色背景上。 */
private fun lunaMark(moonColor: Color): ImageVector =
    ImageVector.Builder(defaultWidth = 72.dp, defaultHeight = 72.dp, viewportWidth = 72f, viewportHeight = 72f)
        .addPath(
            pathData = PathParser().parsePathString("M64.47 45.46A30 30 0 1 1 38.22 6.08A24 24 0 1 0 64.47 45.46Z").toNodes(),
            fill = SolidColor(moonColor),
        )
        .addPath(
            pathData = PathParser().parsePathString(
                "M39 24a2 2 0 0 1 4 0v8a2 2 0 0 1-4 0zM47 18a2 2 0 0 1 4 0v20a2 2 0 0 1-4 0zM55 23a2 2 0 0 1 4 0v10a2 2 0 0 1-4 0z",
            ).toNodes(),
            fill = SolidColor(Color.White),
        )
        .build()
