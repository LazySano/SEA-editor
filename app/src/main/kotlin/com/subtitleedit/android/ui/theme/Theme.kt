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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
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
  var uiScale by mutableFloatStateOf(1.0f)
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
    uiScale = store.getFloat("uiScale", 1.0f).coerceIn(0.70f, 1.40f)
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
  fun chooseUiScale(scale: Float) {
    val clamped = scale.coerceIn(0.70f, 1.40f)
    uiScale = clamped
    store.edit().putFloat("uiScale", clamped).apply()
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

// Retain the original surface hierarchy and readable accent text.
internal fun buildCustomColorScheme(seed: Color, dark: Boolean): ColorScheme {
  val base = if (dark) night else day
  val accent = seed.copy(alpha = 1f)
  fun tone(color: Color): Color {
    val target = if (dark) Color.White else Color.Black
    for (step in 0..20) {
      val candidate = lerp(color, target, step / 20f)
      if (if (dark) candidate.luminance() >= 0.40f else candidate.luminance() <= 0.13f) return candidate
    }
    return target
  }
  fun tint(color: Color) = lerp(color, accent, 0.08f)
  fun container(color: Color) = lerp(color, if (dark) Color.Black else Color.White, if (dark) 0.9f else 0.78f)
  val primary = tone(accent)
  val secondary = tone(lerp(accent, base.secondary, 0.45f))
  val tertiary = tone(lerp(accent, base.tertiary, 0.55f))
  val ink = if (dark) Color.Black else Color.White
  return base.copy(
    primary = primary, onPrimary = ink, primaryContainer = container(primary),
    secondary = secondary, onSecondary = ink, secondaryContainer = container(secondary),
    tertiary = tertiary, onTertiary = ink, tertiaryContainer = container(tertiary),
    surfaceTint = primary, background = tint(base.background), surface = tint(base.surface),
    surfaceContainerLowest = tint(base.surfaceContainerLowest), surfaceContainerLow = tint(base.surfaceContainerLow),
    surfaceContainer = tint(base.surfaceContainer), surfaceContainerHigh = tint(base.surfaceContainerHigh),
    surfaceContainerHighest = tint(base.surfaceContainerHighest)
  )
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
  val baseDensity = LocalDensity.current
  val scaledDensity = remember(baseDensity, SeaPreferences.uiScale) {
    Density(
      density = baseDensity.density * SeaPreferences.uiScale,
      fontScale = baseDensity.fontScale * SeaPreferences.uiScale,
    )
  }
  CompositionLocalProvider(
    LocalConfiguration provides config,
    LocalDensity provides scaledDensity,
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
