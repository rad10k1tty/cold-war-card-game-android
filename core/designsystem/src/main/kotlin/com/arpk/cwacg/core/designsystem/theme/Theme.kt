package com.arpk.cwacg.core.designsystem.theme

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.arpk.cwacg.core.model.Category
import com.arpk.cwacg.core.model.Side

/** Design tokens from UI_UX_SPEC / CARD_RENDERING_SPEC. */
object CwColors {
    val Background = Color(0xFF111714)
    val Surface = Color(0xFF232D26)
    val SurfaceHigh = Color(0xFF2C3830)
    val Gold = Color(0xFFC0AD80)
    val Text = Color(0xFFE4DFCF)
    val Muted = Color(0xFFA5B5A8)
    val Border = Color(0xFF415247)
    val Error = Color(0xFFF1A397)
    val Success = Color(0xFFA5B994)
    val Cia = Color(0xFF365E85)
    val Kgb = Color(0xFF873E38)
    val Military = Color(0xFF566749)
    val Political = Color(0xFF824A40)
    val Economic = Color(0xFF8B713E)
    val Media = Color(0xFF655574)
    val Nation = Color(0xFF53634D)
    val Event = Color(0xFF3E5264)
    val CardDark = Color(0xFF17211B)
    val Danger = Color(0xFF9E3B31)

    fun side(side: Side) = if (side == Side.CIA) Cia else Kgb
    fun category(c: Category) = when (c) {
        Category.MILITARY -> Military
        Category.POLITICAL -> Political
        Category.ECONOMIC -> Economic
        Category.MEDIA -> Media
    }
}

/** Condensed headline family (system condensed fallback; Oswald is not bundled — licence not verified). */
val CondensedFamily: FontFamily = FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
val BodyFamily: FontFamily = FontFamily.Default
val MonoFamily: FontFamily = FontFamily.Monospace

private val CwTypography = Typography(
    displaySmall = TextStyle(fontFamily = CondensedFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, letterSpacing = 4.sp),
    headlineMedium = TextStyle(fontFamily = CondensedFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = 1.sp),
    headlineSmall = TextStyle(fontFamily = CondensedFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleLarge = TextStyle(fontFamily = CondensedFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    titleMedium = TextStyle(fontFamily = CondensedFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 0.5.sp),
    titleSmall = TextStyle(fontFamily = CondensedFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 0.5.sp),
    bodyLarge = TextStyle(fontFamily = BodyFamily, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = BodyFamily, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = BodyFamily, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = CondensedFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 1.sp),
    labelMedium = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontFamily = MonoFamily, fontSize = 12.sp, letterSpacing = 0.5.sp),
)

private val CwColorScheme = darkColorScheme(
    primary = CwColors.Gold,
    onPrimary = CwColors.Background,
    secondary = CwColors.Muted,
    onSecondary = CwColors.Background,
    background = CwColors.Background,
    onBackground = CwColors.Text,
    surface = CwColors.Surface,
    onSurface = CwColors.Text,
    surfaceVariant = CwColors.SurfaceHigh,
    onSurfaceVariant = CwColors.Muted,
    surfaceContainer = CwColors.Surface,
    surfaceContainerHigh = CwColors.SurfaceHigh,
    surfaceContainerHighest = CwColors.SurfaceHigh,
    surfaceContainerLow = CwColors.Surface,
    outline = CwColors.Border,
    error = CwColors.Error,
    onError = CwColors.Background,
)

/** Whether animations should be skipped (setting or system "remove animations"). */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun ColdWarTheme(reducedMotion: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialTheme(colorScheme = CwColorScheme, typography = CwTypography, content = content)
    }
}
