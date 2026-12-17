package ru.otklik.client

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

class Appearance(initialWinter: Boolean = true, private val save: (Boolean) -> Unit = {}) {
    var winter by mutableStateOf(initialWinter)
        private set

    val switchLabel get() = if (winter) "Обычная тема" else "Новогодняя тема"
    val switchIcon get() = if (winter) Icons.Outlined.WbSunny else Icons.Outlined.AcUnit

    fun toggle() {
        winter = !winter
        save(winter)
    }
}

val LocalAppearance = staticCompositionLocalOf<Appearance> { error("Missing app appearance") }

val Ink = Color(0xFF18294A)
val Muted = Color(0xFF586984)
val Green = Color(0xFF13735A)
val Danger = Color(0xFFB32C40)
val Accent @Composable get() = MaterialTheme.colorScheme.primary
val Tint @Composable get() = MaterialTheme.colorScheme.secondaryContainer
val Paper @Composable get() = MaterialTheme.colorScheme.background
val Line @Composable get() = MaterialTheme.colorScheme.outlineVariant
val ActionColor @Composable get() = if (LocalAppearance.current.winter) Color(0xFFCE2145) else Accent

private fun palette(accent: Color, tint: Color, paper: Color, line: Color) = lightColorScheme(
    primary = accent,
    secondary = Muted,
    background = paper,
    surface = Color.White,
    onBackground = Ink,
    onSurface = Ink,
    onSurfaceVariant = Muted,
    outline = Muted,
    outlineVariant = line,
    secondaryContainer = tint,
    onSecondaryContainer = accent,
    error = Danger,
)

val ClassicColors = palette(Color(0xFF345BE0), Color(0xFFEBF0FF), Color(0xFFF5F7FB), Color(0xFFDFE5F0))
val WinterColors = palette(Color(0xFF006B63), Color(0xFFD8F5ED), Color(0xFFEDF6FA), Color(0xFFD3E4ED))
