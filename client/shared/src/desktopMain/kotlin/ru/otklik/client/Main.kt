package ru.otklik.client

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension
import java.util.prefs.Preferences

fun main() = application {
    val model = remember { ClientModel(System.getenv("OTKLIK_API_URL") ?: "http://localhost:8080/api/v1") }
    val appearance = remember {
        val preferences = Preferences.userNodeForPackage(Appearance::class.java)
        Appearance(preferences.getBoolean("winter", true)) { preferences.putBoolean("winter", it) }
    }
    DisposableEffect(model) {
        onDispose { model.close() }
    }
    Window(
        onCloseRequest = { model.closeWindow(::exitApplication) },
        title = "Отклик",
        state = rememberWindowState(width = 1150.dp, height = 800.dp),
        onPreviewKeyEvent = {
            if (it.key == Key.Escape && it.type == KeyEventType.KeyUp && model.canGoBack) {
                model.back()
                true
            } else {
                false
            }
        },
    ) {
        window.minimumSize = Dimension(380, 480)
        OtklikApp(model, appearance)
    }
}
