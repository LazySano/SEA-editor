package com.subtitleedit.android.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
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
  var arabic by mutableStateOf(false)
    private set
  private var systemArabic = false
  fun initialize(context: Context) {
    store = context.getSharedPreferences("sea", Context.MODE_PRIVATE)
    systemArabic = context.resources.configuration.locales[0].language == "ar"
    language = store.getString("language", "system") ?: "system"
    appearance = store.getString("appearance", "system") ?: "system"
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SubtitleEditTheme(content: @Composable () -> Unit) {
  val dark = when (SeaPreferences.appearance) {
    "dark" -> true
    "light" -> false
    else -> isSystemInDarkTheme()
  }
  val locale = java.util.Locale.forLanguageTag(tr("en","ar"))
  val config = android.content.res.Configuration(LocalConfiguration.current).apply { setLocale(locale) }
  CompositionLocalProvider(
    LocalConfiguration provides config,
    LocalLayoutDirection provides if (SeaPreferences.arabic) LayoutDirection.Rtl else LayoutDirection.Ltr
  ) {
    MaterialExpressiveTheme(
      colorScheme = if (dark) night else day,
      shapes = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(26.dp), extraLarge = RoundedCornerShape(32.dp)),
      content = content
    )
  }
}
