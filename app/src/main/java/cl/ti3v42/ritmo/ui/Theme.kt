package cl.ti3v42.ritmo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF176A86),
    secondary = Color(0xFF168357),
    tertiary = Color(0xFFDFaa20),
    error = Color(0xFFC43B43),
    background = Color(0xFFF2F6F7),
    surface = Color(0xFFFFFFFF),
)

@Composable
fun RitmoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = Typography(),
        content = content
    )
}
