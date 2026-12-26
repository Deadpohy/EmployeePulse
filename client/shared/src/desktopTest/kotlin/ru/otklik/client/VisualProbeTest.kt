package ru.otklik.client

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.*
import java.io.File
import kotlin.test.Test

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class VisualProbeTest {
    @Test
    fun render() = runBlocking {
        withContext(Dispatchers.Main) {
            val root = File("../build/visual-check").apply { mkdirs() }
            val model = ClientModel("http://127.0.0.1:8080/api/v1")
            val appearance = Appearance()
            val times = mutableListOf<String>()
            fun capture(name: String, w: Int = 1120, h: Int = 740, scale: Float = 1f) {
                val scene = ImageComposeScene(w, h, density = Density(1f, scale)) { OtklikApp(model, appearance) }
                try {
                    scene.render(System.nanoTime()).close()
                    scene.render(System.nanoTime()+400000000L).use { image ->
                        File(root, "$name.png").writeBytes(image.encodeToData()!!.bytes)
                    }
                } finally { scene.close() }
            }
            suspend fun step(name: String, go: ClientModel.() -> Unit) {
                val start = System.nanoTime()
                model.go()
                withTimeout(20000) { while (model.busy != null) delay(2) }
                times += "$name ${(System.nanoTime()-start)/1000000} ${model.screen} ${model.error}"
                File(root,"times.txt").writeText(times.joinToString("\n"))
                check(model.error == null) { times.last() }
            }
            try {
                capture("winterDesktop",1150,764)
                capture("winterWide",1550,740)
                capture("winterMedium",820,480)
                capture("winterMobile",412,840)
                capture("winterTiny",360,540,1.3f)
                capture("winterTablet",768,1024)
                appearance.toggle()
                capture("classicDesktop")
                capture("classicMobile",360,750)
                appearance.toggle()
                step("loginHR") { email="hr@otklik.local"; password="demo-password"; login() }
                capture("winterMail",1150,764)
                capture("winterCompact",820,480)
                capture("winterMobileMail",382,755)
                capture("winterTinyMail",340,540,1.3f)
                step("management") { polls(true) }
                capture("winterSurveys")
                capture("winterPolls",380,825)
                step("create") { edit() }
                capture("winterEditor",380,630)
                Unit
            } finally {model.close()}
        }
    }
}
