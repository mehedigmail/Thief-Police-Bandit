package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GameColorScheme = lightColorScheme(
    primary = PoliceBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E8FF),
    onPrimaryContainer = DeepNavy,
    secondary = ThiefAmber,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE6C2),
    onSecondaryContainer = Color(0xFF4A2500),
    tertiary = SafeEmerald,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD7F5DC),
    onTertiaryContainer = Color(0xFF0A3812),
    error = BanditCrimson,
    onError = Color.White,
    background = CreamSurface,
    onBackground = SlateInk,
    surface = CreamSurface,
    onSurface = SlateInk,
    surfaceVariant = WarmSand,
    onSurfaceVariant = SoftSlate
)

private val CartoonShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ChorPoliceTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GameColorScheme,
        typography = Typography,
        shapes = CartoonShapes,
        content = content
    )
}
