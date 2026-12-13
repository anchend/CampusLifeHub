package app.campus.lifehub.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import app.campus.lifehub.model.AppThemeMode
import app.campus.lifehub.model.GlassThemePalette

val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun resolveDarkTheme(themeMode: AppThemeMode): Boolean = when (themeMode) {
  AppThemeMode.SYSTEM -> isSystemInDarkTheme()
  AppThemeMode.LIGHT -> false
  AppThemeMode.DARK -> true
}

private fun buildPaletteColorScheme(
  palette: GlassThemePalette,
  dark: Boolean
): ColorScheme {
  val rawPrimary = Color(palette.primaryHex)
  val rawSecondary = Color(palette.secondaryHex)
  val rawTertiary = Color(palette.tertiaryHex)

  return if (dark) {
    val primary = lerp(rawPrimary, Color.White, 0.30f)
    val secondary = lerp(rawSecondary, Color.White, 0.34f)
    val tertiary = lerp(rawTertiary, Color.White, 0.30f)
    val baseBg = lerp(Color(0xFF080D15), rawPrimary, 0.05f)
    val baseSurface = lerp(Color(0xFF111926), rawPrimary, 0.04f)
    darkColorScheme(
      primary = primary,
      onPrimary = lerp(rawPrimary, Color.Black, 0.72f),
      primaryContainer = lerp(rawPrimary, Color.Black, 0.56f),
      onPrimaryContainer = lerp(rawPrimary, Color.White, 0.82f),
      secondary = secondary,
      onSecondary = lerp(rawSecondary, Color.Black, 0.74f),
      secondaryContainer = lerp(rawSecondary, Color.Black, 0.54f),
      onSecondaryContainer = lerp(rawSecondary, Color.White, 0.84f),
      tertiary = tertiary,
      onTertiary = lerp(rawTertiary, Color.Black, 0.74f),
      background = baseBg,
      onBackground = Color(0xFFF1F5F9),
      surface = baseSurface,
      onSurface = Color(0xFFF1F5F9),
      surfaceVariant = lerp(Color(0xFF1A2637), rawPrimary, 0.06f),
      onSurfaceVariant = Color(0xFF94A3B8),
      outline = Color(0xFF334155),
      outlineVariant = Color(0xFF223044)
    )
  } else {
    val baseBg = lerp(Color(0xFFF1F5F9), rawPrimary, 0.045f)
    lightColorScheme(
      primary = rawPrimary,
      onPrimary = Color.White,
      primaryContainer = lerp(rawPrimary, Color.White, 0.82f),
      onPrimaryContainer = lerp(rawPrimary, Color.Black, 0.55f),
      secondary = rawSecondary,
      onSecondary = Color.White,
      secondaryContainer = lerp(rawSecondary, Color.White, 0.84f),
      onSecondaryContainer = lerp(rawSecondary, Color.Black, 0.55f),
      tertiary = rawTertiary,
      onTertiary = Color.White,
      background = baseBg,
      onBackground = Color(0xFF0F172A),
      surface = Color(0xFFFCFDFF),
      onSurface = Color(0xFF0F172A),
      surfaceVariant = lerp(Color(0xFFE6EEF6), rawPrimary, 0.06f),
      onSurfaceVariant = Color(0xFF475569),
      outline = Color(0xFFCBD5E1),
      outlineVariant = Color(0xFFDCE5EE)
    )
  }
}

@Composable
fun LifeHubTheme(
  themeMode: AppThemeMode,
  palette: GlassThemePalette = GlassThemePalette.GLACIER,
  useDynamicColor: Boolean = false,
  content: @Composable () -> Unit
) {
  val dark = resolveDarkTheme(themeMode)
  val context = LocalContext.current

  val colorScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
  } else {
    buildPaletteColorScheme(palette = palette, dark = dark)
  }

  CompositionLocalProvider(LocalIsDarkTheme provides dark) {
    MaterialTheme(
      colorScheme = colorScheme,
      content = content
    )
  }
}
