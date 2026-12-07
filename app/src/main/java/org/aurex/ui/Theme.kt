package org.aurex.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Silver Carbon: cold black, silver, and one sharp red accent.
private val Carbon = Color(0xFF050607)
private val Panel = Color(0xFF0E1012)
private val Raised = Color(0xFF161A1D)
private val Line = Color(0xFF262B30)
private val Silver = Color(0xFFC9CED4)
private val Bright = Color(0xFFEEF1F4)
private val Dim = Color(0xFF7E858C)
private val Steel = Color(0xFF3A4047)
private val Red = Color(0xFFD0202E)

private val AurexColors = darkColorScheme(
    primary = Silver,
    onPrimary = Carbon,
    primaryContainer = Steel,
    onPrimaryContainer = Bright,
    secondaryContainer = Steel,
    onSecondaryContainer = Bright,
    tertiary = Red,
    onTertiary = Bright,
    background = Carbon,
    onBackground = Bright,
    surface = Panel,
    onSurface = Bright,
    surfaceVariant = Raised,
    onSurfaceVariant = Dim,
    outline = Line,
    outlineVariant = Line,
    error = Red,
    onError = Bright
)

// Sharp corners: 4dp everywhere.
private val AurexShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp)
)

@Composable
fun AurexTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AurexColors, shapes = AurexShapes, content = content)
}
