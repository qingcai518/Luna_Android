package jp.co.studio.kaka.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * Lets a ViewModel emit either a server-supplied message or a localized string resource without
 * depending on Android's Context/Resources - resolution to an actual String happens in Compose,
 * at render time, so it always reflects the current app locale.
 */
sealed interface UiText {
    data class Dynamic(val value: String) : UiText

    /** [args] 填进文案里的占位符；其中的 [UiText] 会先解析成字符串。 */
    data class Resource(@StringRes val resId: Int, val args: List<Any> = emptyList()) : UiText

    @Composable
    fun asString(): String = when (this) {
        is Dynamic -> value
        is Resource -> stringResource(resId, *args.map { if (it is UiText) it.asString() else it }.toTypedArray())
    }

    /** Compose 之外（Toast 等）用。 */
    fun resolve(context: Context): String = when (this) {
        is Dynamic -> value
        is Resource -> context.getString(resId, *args.map { if (it is UiText) it.resolve(context) else it }.toTypedArray())
    }
}
