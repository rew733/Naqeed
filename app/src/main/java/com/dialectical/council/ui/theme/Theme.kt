package com.dialectical.council.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.dialectical.council.domain.model.AgentRole

object CouncilColors {
    val StageObsidian = Color(0xFF0D0E12)
    val NavBarObsidian = Color(0xFF11131A)
    val SurfaceElevated = Color(0xFF15171E)
    val SurfaceCardAlt = Color(0xFF1B1E28)
    val HairlineBorder = Color(0xFF252936)
    val AntiqueGold = Color(0xFFD4AF37)
    val MutedGold = Color(0xFF8C7324)
    val IvoryText = Color(0xFFF2EFE9)
    val AshText = Color(0xFFA4A8B8)
    val DimText = Color(0xFF6F7485)

    // ألوان هوية الوكلاء الفلسفيين
    val StructuralBlue = Color(0xFF5B9BD5)
    val ExistentialCrimson = Color(0xFFE05A47)
    val PhenomenologicalEmerald = Color(0xFF4EA885)
    val SynthesizerGold = Color(0xFFD4AF37)
}

fun AgentRole.accentColor(): Color = when (this) {
    AgentRole.STRUCTURAL_DISSECTOR -> CouncilColors.StructuralBlue
    AgentRole.EXISTENTIAL_REBEL -> CouncilColors.ExistentialCrimson
    AgentRole.PHENOMENOLOGICAL_GUARDIAN -> CouncilColors.PhenomenologicalEmerald
    AgentRole.DIALECTICAL_SYNTHESIZER -> CouncilColors.SynthesizerGold
}

/**
 * نمط طباعي أدبي مخصص لعرض الأبيات الشعرية والشذرات المشكولة بتباعد مريح للعين.
 */
val PoetryVerseTextStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 29.sp,
    color = CouncilColors.IvoryText
)

private val CouncilDarkColorScheme = darkColorScheme(
    primary = CouncilColors.AntiqueGold,
    onPrimary = CouncilColors.StageObsidian,
    primaryContainer = CouncilColors.MutedGold.copy(alpha = 0.25f),
    onPrimaryContainer = CouncilColors.AntiqueGold,
    secondary = CouncilColors.StructuralBlue,
    onSecondary = CouncilColors.StageObsidian,
    tertiary = CouncilColors.PhenomenologicalEmerald,
    onTertiary = CouncilColors.StageObsidian,
    background = CouncilColors.StageObsidian,
    onBackground = CouncilColors.IvoryText,
    surface = CouncilColors.SurfaceElevated,
    onSurface = CouncilColors.IvoryText,
    surfaceVariant = CouncilColors.SurfaceCardAlt,
    onSurfaceVariant = CouncilColors.AshText,
    outline = CouncilColors.HairlineBorder,
    error = CouncilColors.ExistentialCrimson,
    onError = CouncilColors.IvoryText
)

private val CouncilTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 30.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 25.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 22.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun DialecticalCouncilTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = CouncilDarkColorScheme,
            typography = CouncilTypography,
            content = content
        )
    }
}
