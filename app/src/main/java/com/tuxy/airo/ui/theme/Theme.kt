package com.tuxy.airo.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightScheme = lightColorScheme(
    primary = Ocean40,
    onPrimary = Color.White,
    primaryContainer = Ocean90,
    onPrimaryContainer = Ocean10,
    inversePrimary = Ocean80,
    secondary = Sand40,
    onSecondary = Color.White,
    secondaryContainer = Sand90,
    onSecondaryContainer = Sand10,
    tertiary = Dusk40,
    onTertiary = Color.White,
    tertiaryContainer = Dusk90,
    onTertiaryContainer = Dusk10,
    background = Neutral98,
    onBackground = Neutral10,
    surface = Neutral98,
    onSurface = Neutral10,
    surfaceVariant = NeutralVariant90,
    onSurfaceVariant = NeutralVariant30,
    surfaceTint = Ocean40,
    inverseSurface = Neutral20,
    inverseOnSurface = Neutral95,
    error = Error40,
    onError = Color.White,
    errorContainer = Error90,
    onErrorContainer = Error10,
    outline = NeutralVariant50,
    outlineVariant = NeutralVariant80,
    scrim = Color.Black,
    surfaceBright = Neutral98,
    surfaceDim = Color(0xFFD5DBDE),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F5F7),
    surfaceContainer = Color(0xFFEBF1F3),
    surfaceContainerHigh = Color(0xFFE5EBEE),
    surfaceContainerHighest = Color(0xFFDFE6E9),
)

private val DarkScheme = darkColorScheme(
    primary = Ocean80,
    onPrimary = Ocean20,
    primaryContainer = Ocean30,
    onPrimaryContainer = Ocean90,
    inversePrimary = Ocean40,
    secondary = Sand80,
    onSecondary = Sand20,
    secondaryContainer = Sand30,
    onSecondaryContainer = Sand90,
    tertiary = Dusk80,
    onTertiary = Dusk20,
    tertiaryContainer = Dusk30,
    onTertiaryContainer = Dusk90,
    background = Neutral6,
    onBackground = Neutral90,
    surface = Neutral6,
    onSurface = Neutral90,
    surfaceVariant = NeutralVariant30,
    onSurfaceVariant = NeutralVariant80,
    surfaceTint = Ocean80,
    inverseSurface = Neutral90,
    inverseOnSurface = Neutral20,
    error = Error80,
    onError = Error10,
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Error90,
    outline = Color(0xFF899295),
    outlineVariant = NeutralVariant30,
    scrim = Color.Black,
    surfaceBright = Color(0xFF31383B),
    surfaceDim = Neutral6,
    surfaceContainerLowest = Color(0xFF060A0C),
    surfaceContainerLow = Color(0xFF101619),
    surfaceContainer = Color(0xFF151B1E),
    surfaceContainerHigh = Color(0xFF1B2225),
    surfaceContainerHighest = Color(0xFF21292C),
)

private fun ColorScheme.amoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF070A0C),
    surfaceContainer = Color(0xFF0B1012),
    surfaceContainerHigh = Color(0xFF101619),
    surfaceContainerHighest = Color(0xFF151B1E),
)

/**
 * The app theme. Material 3 Expressive motion is always on; dynamic colour is
 * opt-in (Settings → Appearance) so the brand palette stays recognisable.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AiroTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseScheme = when {
        dynamicColor && supportsDynamic ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkScheme
        else -> LightScheme
    }
    val colorScheme = if (pureBlack && darkTheme) baseScheme.amoled() else baseScheme

    val view = LocalView.current
    val activity = context.findActivity()
    if (!view.isInEditMode) {
        SideEffect {
            val window = activity?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = AiroShapes,
        typography = AiroTypography,
        content = content,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
