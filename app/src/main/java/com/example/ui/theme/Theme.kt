package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val LightGreenColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhite,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = EmeraldLight,
    onSecondary = PureWhite,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = OnEmeraldContainer,
    tertiary = GoldAccent,
    onTertiary = PureWhite,
    background = MintSurface,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = ColorTokens.SurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = SoftCardBorder,
    error = DangerRed,
    onError = PureWhite,
    errorContainer = DangerBg,
    onErrorContainer = DangerText
)

private object ColorTokens {
    val SurfaceVariant = androidx.compose.ui.graphics.Color(0xFFEAF4EE)
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BusinessKhataTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightGreenColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
