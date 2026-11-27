package it.bitpolito.mootopay.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.bitpolito.mootopay.R

/** BitPolito App (Hub) official light palette tokens. */
val BpBg = Color(0xFFF9F9F9)
val BpSurface = Color(0xFFFFFFFF)
val BpSurface2 = Color(0xFFF2F4FA)
val BpBlue = Color(0xFF001CE0)
val BpBlueHover = Color(0xFF0015B8)
val BpBlueMid = Color(0xFF2845F5)
val BpBlueSoft = Color(0xFFEEF1FF)
val BpBlueMist = Color(0xFFE3E8FF)
val BpBlueInk = Color(0xFF071470)
val BpInk = Color(0xFF111C54)
val BpMuted = Color(0xFF4B5A94)
val BpLine = Color(0xFFE6E9F2)
val BpAccentLine = Color(0xFFC7D0FF)

val BpSuccess = Color(0xFF0F7A53)
val BpSuccessBg = Color(0xFFEBF9F3)
val BpSuccessLine = Color(0xFFBDE8D6)

val BpDanger = Color(0xFFC62845)
val BpDangerBg = Color(0xFFFFF1F3)
val BpDangerLine = Color(0xFFF8CCD4)
val BpDangerInk = Color(0xFF991F36)

val BpWarnBg = Color(0xFFFFF9E6)
val BpWarnLine = Color(0xFFF1DD9D)
val BpWarnInk = Color(0xFF705100)

val MooPaper = BpBg
val MooBlue = BpBlue

@Immutable
data class MooPalette(
    val bg: Color = BpBg,
    val surface: Color = BpSurface,
    val surface2: Color = BpSurface2,
    val ink: Color = BpInk,
    val blueInk: Color = BpBlueInk,
    val muted: Color = BpMuted,
    val line: Color = BpLine,
    val accentLine: Color = BpAccentLine,
    val blue: Color = BpBlue,
    val blueMid: Color = BpBlueMid,
    val blueSoft: Color = BpBlueSoft,
    val blueMist: Color = BpBlueMist,
    val success: Color = BpSuccess,
    val successBg: Color = BpSuccessBg,
    val successLine: Color = BpSuccessLine,
    val danger: Color = BpDanger,
    val dangerBg: Color = BpDangerBg,
    val dangerLine: Color = BpDangerLine,
    val dangerInk: Color = BpDangerInk,
    val warnBg: Color = BpWarnBg,
    val warnLine: Color = BpWarnLine,
    val warnInk: Color = BpWarnInk,
    val brandGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF001CE0), Color(0xFF2F4DFF), Color(0xFF5C76FF))
    ),
    val ctaGradient: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF001CE0), Color(0xFF2440F2))
    ),
    val pageWashGradient: Brush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to Color(0xFFEDF0FF),
            0.24f to Color(0xFFF5F7FD),
            0.48f to BpBg,
            1.0f to BpBg,
        )
    ),
    val highlightCardGradient: Brush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to Color(0xFFF3F5FF),
            0.50f to BpSurface,
            1.0f to BpSurface,
        )
    ),
    val badgeGradient: Brush = Brush.linearGradient(
        colors = listOf(BpBlueSoft, BpSurface)
    ),
    val emblemGradient: Brush = Brush.linearGradient(
        colors = listOf(BpBlueMist, BpSurface)
    ),
    val dockFadeGradient: Brush = Brush.verticalGradient(
        colors = listOf(BpBg.copy(alpha = 0f), BpBg)
    ),
)

private val LocalMooPalette = staticCompositionLocalOf { MooPalette() }

object MooTheme {
    val palette: MooPalette
        @Composable get() = LocalMooPalette.current
}

private val MooLightColors = lightColorScheme(
    primary = BpBlue,
    onPrimary = Color.White,
    primaryContainer = BpBlueSoft,
    onPrimaryContainer = BpBlueInk,
    secondary = BpBlueMid,
    onSecondary = Color.White,
    secondaryContainer = BpBlueMist,
    onSecondaryContainer = BpBlueInk,
    tertiary = BpBlueInk,
    onTertiary = Color.White,
    tertiaryContainer = BpSurface2,
    onTertiaryContainer = BpInk,
    background = BpBg,
    onBackground = BpInk,
    surface = BpSurface,
    onSurface = BpInk,
    surfaceVariant = BpSurface2,
    onSurfaceVariant = BpMuted,
    outline = BpLine,
    outlineVariant = BpLine,
    error = BpDanger,
    onError = Color.White,
    errorContainer = BpDangerBg,
    onErrorContainer = BpDangerInk,
)

@OptIn(ExperimentalTextApi::class)
val PlusJakartaSans = FontFamily(
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800))
    ),
)

private val MooTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 46.sp,
        lineHeight = 52.sp,
        letterSpacing = (-1.6).sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-1.0).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.7).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.3.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp
    ),
)

private val MooShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun MooToPayTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalMooPalette provides MooPalette()) {
        MaterialTheme(
            colorScheme = MooLightColors,
            typography = MooTypography,
            shapes = MooShapes,
            content = content
        )
    }
}
