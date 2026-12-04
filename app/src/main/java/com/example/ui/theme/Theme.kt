package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HollowApeColorScheme = darkColorScheme(
    primary = BloodCrimson,
    onPrimary = BoneWhite,
    primaryContainer = DarkCrimson,
    onPrimaryContainer = BoneWhite,
    secondary = FlashlightAmber,
    onSecondary = VoidBlack,
    tertiary = EmergencyGreen,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = BoneWhite,
    surface = BunkerSurface,
    onSurface = BoneWhite,
    surfaceVariant = BunkerSurfaceElevated,
    onSurfaceVariant = AshGray,
    outline = BorderSteel,
    error = GlowingRed,
    onError = BoneWhite
)

private val HollowApeShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun HollowApeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HollowApeColorScheme,
        typography = HorrorTypography,
        shapes = HollowApeShapes,
        content = content
    )
}
