package com.subtitleedit.android.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

object SeaPreferences {
  private lateinit var store: android.content.SharedPreferences
  var language by mutableStateOf("system")
    private set
  var appearance by mutableStateOf("system")
    private set
  var themeAccent by mutableStateOf("ocean")
    private set
  var customColorArgb by mutableIntStateOf(0xFF005E78.toInt())
    private set
  var arabic by mutableStateOf(false)
    private set
  private var systemArabic = false
  fun initialize(context: Context) {
    store = context.getSharedPreferences("sea", Context.MODE_PRIVATE)
    systemArabic = context.resources.configuration.locales[0].language == "ar"
    language = store.getString("language", "system") ?: "system"
    appearance = store.getString("appearance", "system") ?: "system"
    themeAccent = store.getString("themeAccent", "ocean") ?: "ocean"
    customColorArgb = store.getInt("customColorArgb", 0xFF005E78.toInt())
    arabic = language == "ar" || language == "system" && systemArabic
  }
  fun chooseLanguage(code: String) {
    language = code
    arabic = code == "ar" || code == "system" && systemArabic
    store.edit().putString("language", code).apply()
  }
  fun chooseTheme(code: String) {
    appearance = code
    store.edit().putString("appearance", code).apply()
  }
  fun chooseThemeAccent(code: String) {
    themeAccent = code
    store.edit().putString("themeAccent", code).apply()
  }
  fun chooseCustomColor(argb: Int) {
    val opaque = argb or 0xFF000000.toInt()
    customColorArgb = opaque
    themeAccent = "custom"
    store.edit().putInt("customColorArgb", opaque).putString("themeAccent", "custom").apply()
  }
}

fun tr(en: String, ar: String) = if (SeaPreferences.arabic) ar else en

private val day = lightColorScheme(
  primary = Color(0xFF005E78), onPrimary = Color.White,
  primaryContainer = Color(0xFFBAEAFF), onPrimaryContainer = Color(0xFF00364A),
  secondary = Color(0xFF006B61), secondaryContainer = Color(0xFF9AF5E1),
  onSecondaryContainer = Color(0xFF003B34), tertiary = Color(0xFF5558A3),
  tertiaryContainer = Color(0xFFE3DFFF), onTertiaryContainer = Color(0xFF262569),
  background = Color(0xFFF4FAFC), surface = Color(0xFFF4FAFC), surfaceContainerLowest = Color.White,
  surfaceContainerLow = Color(0xFFEAF4F8), surfaceContainer = Color(0xFFE1EFF4),
  surfaceContainerHigh = Color(0xFFD9EAF0), surfaceContainerHighest = Color(0xFFD2E4EB),
  onSurface = Color(0xFF102932), onSurfaceVariant = Color(0xFF405A65), outlineVariant = Color(0xFFC1D6DE)
)
private val night = darkColorScheme(
  primary = Color(0xFF81D5FF), onPrimary = Color(0xFF00354A),
  primaryContainer = Color(0xFF004E69), onPrimaryContainer = Color(0xFFCBEEFF),
  secondary = Color(0xFF72DBC9), secondaryContainer = Color(0xFF005046),
  onSecondaryContainer = Color(0xFFA1F7E5), tertiary = Color(0xFFBFC1FF),
  tertiaryContainer = Color(0xFF383B78), onTertiaryContainer = Color(0xFFE6E5FF),
  background = Color(0xFF08151D), surface = Color(0xFF08151D), surfaceContainerLowest = Color(0xFF061117),
  surfaceContainerLow = Color(0xFF10232D), surfaceContainer = Color(0xFF152B36),
  surfaceContainerHigh = Color(0xFF1B3441), surfaceContainerHighest = Color(0xFF243E4A),
  onSurface = Color(0xFFE4F4FC), onSurfaceVariant = Color(0xFFB2CAD5), outlineVariant = Color(0xFF34505F)
)

private fun buildCustomColorScheme(seed: Color, dark: Boolean): ColorScheme {
  val opaqueSeed = seed.copy(alpha = 1f)
  return if (dark) {
    val primary = lerp(opaqueSeed, Color.White, 0.52f)
    val onPrimary = if (primary.luminance() > 0.5f) Color(0xFF0A1418) else Color.White
    val primaryContainer = lerp(opaqueSeed, Color.Black, 0.42f)
    val onPrimaryContainer = lerp(opaqueSeed, Color.White, 0.84f)
    val secondary = lerp(opaqueSeed, Color(0xFF8FD3C8), 0.45f)
    val secondaryContainer = lerp(secondary, Color.Black, 0.58f)
    val bg = lerp(Color(0xFF0B1115), opaqueSeed, 0.08f)
    darkColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = primaryContainer,
      onPrimaryContainer = onPrimaryContainer,
      secondary = secondary,
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = lerp(secondary, Color.White, 0.82f),
      tertiary = lerp(opaqueSeed, Color(0xFFBFC1FF), 0.55f),
      tertiaryContainer = lerp(opaqueSeed, Color(0xFF2B2D5C), 0.65f),
      onTertiaryContainer = Color(0xFFE6E5FF),
      background = bg,
      surface = bg,
      surfaceContainerLowest = lerp(Color(0xFF060A0D), opaqueSeed, 0.05f),
      surfaceContainerLow = lerp(Color(0xFF10191F), opaqueSeed, 0.09f),
      surfaceContainer = lerp(Color(0xFF152028), opaqueSeed, 0.11f),
      surfaceContainerHigh = lerp(Color(0xFF1C2933), opaqueSeed, 0.13f),
      surfaceContainerHighest = lerp(Color(0xFF24333F), opaqueSeed, 0.15f),
      onSurface = Color(0xFFE9F2F7),
      onSurfaceVariant = Color(0xFFB6C6D0),
      outlineVariant = lerp(Color(0xFF344956), opaqueSeed, 0.22f),
    )
  } else {
    val primary = if (opaqueSeed.luminance() > 0.65f) lerp(opaqueSeed, Color.Black, 0.35f) else opaqueSeed
    val onPrimary = if (primary.luminance() > 0.5f) Color(0xFF0E1A1E) else Color.White
    val primaryContainer = lerp(opaqueSeed, Color.White, 0.78f)
    val onPrimaryContainer = lerp(opaqueSeed, Color.Black, 0.62f)
    val secondary = lerp(primary, Color(0xFF006B61), 0.35f)
    val bg = lerp(Color(0xFFF6FAFC), opaqueSeed, 0.04f)
    lightColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = primaryContainer,
      onPrimaryContainer = onPrimaryContainer,
      secondary = secondary,
      secondaryContainer = lerp(secondary, Color.White, 0.78f),
      onSecondaryContainer = lerp(secondary, Color.Black, 0.62f),
      tertiary = lerp(primary, Color(0xFF5558A3), 0.5f),
      tertiaryContainer = Color(0xFFE3DFFF),
      onTertiaryContainer = Color(0xFF262569),
      background = bg,
      surface = bg,
      surfaceContainerLowest = Color.White,
      surfaceContainerLow = lerp(Color(0xFFEDF4F8), opaqueSeed, 0.06f),
      surfaceContainer = lerp(Color(0xFFE3EEF3), opaqueSeed, 0.08f),
      surfaceContainerHigh = lerp(Color(0xFFD9E8EF), opaqueSeed, 0.10f),
      surfaceContainerHighest = lerp(Color(0xFFD0E2EB), opaqueSeed, 0.12f),
      onSurface = Color(0xFF102026),
      onSurfaceVariant = Color(0xFF425760),
      outlineVariant = lerp(Color(0xFFC2D2DA), opaqueSeed, 0.18f),
    )
  }
}

private val accentSeeds = mapOf(
  "emerald" to Color(0xFF006E4B),
  "violet" to Color(0xFF6750A4),
  "rose" to Color(0xFF9C3665),
  "amber" to Color(0xFF8C5300),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SubtitleEditTheme(content: @Composable () -> Unit) {
  val dark = when (SeaPreferences.appearance) {
    "dark" -> true
    "light" -> false
    else -> isSystemInDarkTheme()
  }
  val scheme = when (SeaPreferences.themeAccent) {
    "custom" -> buildCustomColorScheme(Color(SeaPreferences.customColorArgb), dark)
    in accentSeeds -> buildCustomColorScheme(accentSeeds.getValue(SeaPreferences.themeAccent), dark)
    else -> if (dark) night else day
  }
  val locale = java.util.Locale.forLanguageTag(tr("en","ar"))
  val config = android.content.res.Configuration(LocalConfiguration.current).apply { setLocale(locale) }
  CompositionLocalProvider(
    LocalConfiguration provides config,
    LocalLayoutDirection provides if (SeaPreferences.arabic) LayoutDirection.Rtl else LayoutDirection.Ltr
  ) {
    MaterialExpressiveTheme(
      colorScheme = scheme,
      shapes = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(26.dp), extraLarge = RoundedCornerShape(32.dp)),
      content = content
    )
  }
}
