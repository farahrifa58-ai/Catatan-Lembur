package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class StatusColors(
    val isDark: Boolean,
    val approvedContainer: Color,
    val onApprovedContainer: Color,
    val approvedAccent: Color,
    val pendingContainer: Color,
    val onPendingContainer: Color,
    val pendingAccent: Color,
    val rejectedContainer: Color,
    val onRejectedContainer: Color,
    val rejectedAccent: Color,
    val headerBackgroundStart: Color,
    val headerBackgroundEnd: Color,
    val onHeaderBackground: Color,
    val headerSubtitle: Color,
    val cardBorder: Color
)

private val LightStatusColors = StatusColors(
    isDark = false,
    approvedContainer = ApprovedBgLight,
    onApprovedContainer = ApprovedFgLight,
    approvedAccent = ApprovedAccent,
    pendingContainer = PendingBgLight,
    onPendingContainer = PendingFgLight,
    pendingAccent = PendingAccent,
    rejectedContainer = RejectedBgLight,
    onRejectedContainer = RejectedFgLight,
    rejectedAccent = RejectedAccent,
    headerBackgroundStart = DeepSlateIndigoLight,
    headerBackgroundEnd = RoyalIndigoLight,
    onHeaderBackground = Color.White,
    headerSubtitle = Color(0xFFDBEAFE),
    cardBorder = Color(0xFFCEDAE9)
)

private val DarkStatusColors = StatusColors(
    isDark = true,
    approvedContainer = ApprovedBgDark,
    onApprovedContainer = ApprovedFgDark,
    approvedAccent = ApprovedAccent,
    pendingContainer = PendingBgDark,
    onPendingContainer = PendingFgDark,
    pendingAccent = PendingAccent,
    rejectedContainer = RejectedBgDark,
    onRejectedContainer = RejectedFgDark,
    rejectedAccent = RejectedAccent,
    headerBackgroundStart = Color(0xFF131C31),
    headerBackgroundEnd = Color(0xFF1E3A8A),
    onHeaderBackground = Color(0xFFF8FAFC),
    headerSubtitle = Color(0xFF93C5FD),
    cardBorder = Color(0xFF28344B)
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

private val LightColorScheme = lightColorScheme(
    primary = RoyalIndigoLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = EmeraldTertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = RoyalIndigoDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = EmeraldTertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

@Composable
fun CatatLemburTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
