package com.electricion.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Brand colours: deep navy with an electric amber accent. */
object Brand {
    val Navy = Color(0xFF14284B)
    val NavyLight = Color(0xFF2B4C7E)
    val Amber = Color(0xFFFFB300)
    val AmberDark = Color(0xFFC68400)
    val Surface = Color(0xFFF6F8FC)
    val Ok = Color(0xFF2E7D32)
    val Bad = Color(0xFFC62828)
}

private val colors = lightColorScheme(
    primary = Brand.Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E3F8),
    onPrimaryContainer = Brand.Navy,
    secondary = Brand.AmberDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE8B0),
    onSecondaryContainer = Color(0xFF3D2A00),
    tertiary = Brand.NavyLight,
    background = Brand.Surface,
    onBackground = Color(0xFF1A1C20),
    surface = Color.White,
    onSurface = Color(0xFF1A1C20),
    surfaceVariant = Color(0xFFE7ECF4),
    onSurfaceVariant = Color(0xFF44474E),
    outline = Color(0xFFB8C2D3),
    error = Brand.Bad,
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val base = Typography()
private val typography = base.copy(
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp),
)

@Composable
fun ElectricionTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, shapes = shapes, typography = typography, content = content)
}
