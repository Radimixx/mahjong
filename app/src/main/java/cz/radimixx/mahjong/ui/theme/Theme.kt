package cz.radimixx.mahjong.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Gold = Color(0xFFE6B450)
val GoldDark = Color(0xFFB8862B)
val Jade = Color(0xFF2E9E6E)
val PanelColor = Color(0xE6142420)
val GemColor = Color(0xFF7FD6FF)

private val scheme = darkColorScheme(
    primary = Gold,
    onPrimary = Color(0xFF2A1D00),
    secondary = Jade,
    onSecondary = Color.White,
    background = Color(0xFF0F2A22),
    onBackground = Color(0xFFF3EEDF),
    surface = Color(0xFF173A30),
    onSurface = Color(0xFFF3EEDF),
    surfaceVariant = Color(0xFF214A3E),
    onSurfaceVariant = Color(0xFFD2CDBE),
    error = Color(0xFFFF6B5B),
)

@Composable
fun MahjongTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
