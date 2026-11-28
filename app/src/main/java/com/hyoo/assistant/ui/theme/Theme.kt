package com.hyoo.assistant.ui.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyoo.assistant.R
import com.hyoo.assistant.domain.model.AssistantSettings

val HyooTeal = Color(0xFF4DE1C1)
val HyooViolet = Color(0xFF8B7BFF)
val HyooInk = Color(0xFF0B0F14)
val HyooSurface = Color(0xFF121822)
val HyooSurfaceHigh = Color(0xFF1A2230)
val HyooMuted = Color(0xFF9AA7B8)
val HyooOutline = Color(0xFF263243)
val HyooError = Color(0xFFFF6B6B)
val HyooSuccess = Color(0xFF55E38F)
val HyooAmber = Color(0xFFFFC46B)

val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalHighContrast = staticCompositionLocalOf { false }

private val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
)

private val HyooColors = darkColorScheme(
    primary = HyooTeal,
    onPrimary = Color(0xFF06201B),
    primaryContainer = Color(0xFF123A33),
    onPrimaryContainer = Color(0xFFC8FFF2),
    secondary = HyooViolet,
    onSecondary = Color(0xFF120A2E),
    background = HyooInk,
    onBackground = Color(0xFFEAF0F7),
    surface = HyooSurface,
    onSurface = Color(0xFFEAF0F7),
    surfaceVariant = HyooSurfaceHigh,
    onSurfaceVariant = HyooMuted,
    outline = HyooOutline,
    outlineVariant = Color(0xFF1B2534),
    error = HyooError,
    onError = Color(0xFF2A0808),
    tertiary = HyooAmber,
)

private val HyooContrastColors = darkColorScheme(
    primary = Color(0xFF6FF5D8),
    onPrimary = Color(0xFF001A15),
    primaryContainer = Color(0xFF0F3B33),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFB4A6FF),
    onSecondary = Color(0xFF0A0522),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0E1116),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF141A22),
    onSurfaceVariant = Color(0xFFD6DEE8),
    outline = Color(0xFF5A6B80),
    error = Color(0xFFFF8A8A),
    onError = Color(0xFF1F0000),
    tertiary = Color(0xFFFFD489),
)

private fun typography(): Typography = Typography(
    displaySmall = TextStyle(fontFamily = Vazirmatn, fontSize = 32.sp, lineHeight = 42.sp, fontWeight = FontWeight.Medium),
    headlineMedium = TextStyle(fontFamily = Vazirmatn, fontSize = 26.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium),
    headlineSmall = TextStyle(fontFamily = Vazirmatn, fontSize = 22.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium),
    titleLarge = TextStyle(fontFamily = Vazirmatn, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontFamily = Vazirmatn, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontFamily = Vazirmatn, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = Vazirmatn, fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = Vazirmatn, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = Vazirmatn, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Vazirmatn, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = Vazirmatn, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = Vazirmatn, fontSize = 11.sp, lineHeight = 14.sp),
)

private val HyooShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * System-level reasons to calm the animation down: the user asked Android to
 * remove animations, or the phone is in battery saver.
 */
@Composable
private fun systemReduceMotion(): Boolean {
    val context = LocalContext.current
    var reduce by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        fun update() {
            val scale = runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f,
                )
            }.getOrDefault(1f)
            val saver = runCatching { power?.isPowerSaveMode == true }.getOrDefault(false)
            reduce = scale == 0f || saver
        }
        update()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) = update()
        }
        val registered = runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.isSuccess
        onDispose {
            if (registered) runCatching { context.unregisterReceiver(receiver) }
        }
    }
    return reduce
}

@Composable
fun HyooTheme(settings: AssistantSettings, content: @Composable () -> Unit) {
    val calm = settings.reduceMotion || systemReduceMotion()
    CompositionLocalProvider(
        LocalReduceMotion provides calm,
        LocalHighContrast provides settings.highContrast,
    ) {
        MaterialTheme(
            colorScheme = if (settings.highContrast) HyooContrastColors else HyooColors,
            typography = typography(),
            shapes = HyooShapes,
            content = content,
        )
    }
}
