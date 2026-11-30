package be.transitwatch.mobile

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Tw {
    val Bg = Color(0xFF0B1020)
    val Surface = Color(0xFF151C33)
    val SurfaceHigh = Color(0xFF1E2747)
    val Stroke = Color(0xFF2A345A)
    val Accent = Color(0xFF3D8BFF)
    val Accent2 = Color(0xFF7B5CFF)
    val Yellow = Color(0xFFFFC83D)
    val Green = Color(0xFF2ED47A)
    val Orange = Color(0xFFFF9F43)
    val Red = Color(0xFFFF5470)
    val Text = Color(0xFFF2F5FF)
    val TextDim = Color(0xFF9AA4C4)
}

private val colors = darkColorScheme(
    primary = Tw.Accent,
    onPrimary = Color.White,
    secondary = Tw.Accent2,
    background = Tw.Bg,
    onBackground = Tw.Text,
    surface = Tw.Surface,
    onSurface = Tw.Text,
    surfaceVariant = Tw.SurfaceHigh,
    onSurfaceVariant = Tw.TextDim,
    outline = Tw.Stroke,
    error = Tw.Red,
)

// Tous les textes sont blancs par défaut (le fond de l'app est sombre)
private val typography = Typography(
    headlineLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp, color = Tw.Text),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Tw.Text),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Tw.Text),
    bodyLarge = TextStyle(fontSize = 16.sp, color = Tw.Text),
    bodyMedium = TextStyle(fontSize = 15.sp, color = Tw.Text),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun TransitTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography) {
        // Couleur de texte par défaut : blanc, pour tous les textes sans couleur précisée
        CompositionLocalProvider(
            LocalContentColor provides Tw.Text,
            content = content,
        )
    }
}
