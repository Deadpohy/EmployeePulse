package ru.otklik.client

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LoginScreen(model: ClientModel, wide: Boolean, compact: Boolean, onLogin: () -> Unit) {
    val winter = LocalAppearance.current.winter
    Row(Modifier.fillMaxSize().background(if (wide || winter) Paper else Color.White)) {
        if (wide) {
            if (winter) {
                WinterGreeting(Modifier.weight(1.1f).fillMaxHeight(), wide = true, compact = compact)
            } else {
                ClassicGreeting(Modifier.weight(0.9f).fillMaxHeight())
            }
        }
        Column(
            Modifier.weight(if (winter) 1f else 1.2f).fillMaxHeight().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (wide) {
                ThemeSwitch(Modifier.align(Alignment.End).padding(top = 16.dp, end = 20.dp))
            } else if (winter) {
                WinterGreeting(Modifier.fillMaxWidth(), wide = false, compact = compact)
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Brand()
                    Spacer(Modifier.weight(1f))
                    ThemeSwitch()
                }
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.widthIn(max = 476.dp).fillMaxWidth()
                    .padding(horizontal = if (wide) 24.dp else 14.dp, vertical = if (wide) 24.dp else 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                LoginForm(model, wide, onLogin)
            }
            Spacer(Modifier.weight(1f))
            if (wide && !compact) Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
private fun LoginForm(model: ClientModel, wide: Boolean, onLogin: () -> Unit) {
    var visible by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val ready = model.busy == null
    val winter = LocalAppearance.current.winter
    Column(
        Modifier.fillMaxWidth().shadow(if (winter) 3.dp else 0.dp, CardShape)
            .background(Color.White, CardShape).padding(if (wide) 32.dp else 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Вход в Отклик", fontWeight = FontWeight.Bold, color = Ink, fontSize = 27.sp, lineHeight = 34.sp)
        Subtitle("Используйте рабочую почту и пароль.")
        Field(
            "Рабочая почта",
            model.email,
            { model.email = it },
            model.fields["email"],
            "name@company.ru",
            keyboard = KeyboardType.Email,
            enabled = ready,
        )
        Field(
            "Пароль",
            model.password,
            { model.password = it },
            model.fields["password"],
            keyboard = KeyboardType.Password,
            enabled = ready,
            masked = !visible,
            trailing = {
                RoundAction(
                    if (visible) "Скрыть пароль" else "Показать пароль",
                    if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    action = { visible = !visible },
                )
            },
        )
        if (settings || model.fields.containsKey("server")) {
            Field(
                "Адрес API",
                model.server,
                { model.server = it },
                model.fields["server"],
                keyboard = KeyboardType.Uri,
                enabled = ready,
            )
        }
        Feedback(model)
        Primary("Войти", onLogin, Modifier.fillMaxWidth(), enabled = ready)
        TextButton({ settings = !settings }, Modifier.align(Alignment.CenterHorizontally), enabled = ready) {
            Icon(Icons.Outlined.Tune, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (settings) "Скрыть настройки" else "Настройки подключения")
        }
    }
}

@Composable
private fun ClassicGreeting(modifier: Modifier) {
    Column(
        modifier.background(
            Brush.linearGradient(listOf(Color(0xFF152956), Color(0xFF2849A3))),
        ).padding(40.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Brand(light = true)
        Spacer(Modifier.weight(1f))
        EnvelopeArt(Modifier.fillMaxWidth().heightIn(max = 300.dp).aspectRatio(1.38f))
        Spacer(Modifier.height(32.dp))
        Text(
            "Почта и опросы",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 31.sp,
            lineHeight = 38.sp,
        )
        Text(
            "Общайтесь с коллегами и делитесь мнением о работе команды.",
            Modifier.padding(top = 12.dp),
            color = Color(0xFFDBE4FF),
            fontSize = 17.sp,
            lineHeight = 26.sp,
        )
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun EnvelopeArt(modifier: Modifier) {
    val accent = Accent
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val gold = Color(0xFFFFC45B)
        fun p(x: Float, y: Float) = Offset(w * x, h * y)
        fun polygon(color: Color, points: List<Offset>) {
            val shape = Path()
            shape.moveTo(points.first().x, points.first().y)
            for (point in points.drop(1)) shape.lineTo(point.x, point.y)
            shape.close()
            drawPath(shape, color)
        }
        drawCircle(Color(0xFF365DC9), h * 0.46f, p(.5f, .5f))
        drawCircle(Color(0xFF658AFF), h * .41f, p(.5f, .5f), style = Stroke(width = 1.5.dp.toPx()))
        drawCircle(gold, h * .038f, p(.12f, .32f))
        drawCircle(Color.White, h * .018f, p(.89f, .65f))
        drawCircle(Color(0xFF99BCFF), h * .026f, p(.19f, .88f))
        polygon(Color(0xFF91ADFF), listOf(p(.19f, .43f), p(.5f, .13f), p(.81f, .43f), p(.5f, .77f)))
        drawRoundRect(Color.White, p(.29f, .19f), Size(w * .42f, h * .58f), CornerRadius(w * .032f))
        for (i in 0..2) {
            drawLine(
                if (i == 0) accent else Color(0xFFCFDBFF),
                p(.36f, .31f + i * .096f),
                p(if (i == 0) .5f else .62f, .31f + i * .096f),
                w * .022f,
                StrokeCap.Round,
            )
        }
        polygon(Color(0xFFB4CCFF), listOf(p(.19f, .43f), p(.5f, .68f), p(.81f, .43f), p(.81f, .86f), p(.19f, .86f)))
        polygon(Color(0xFFE0EAFF), listOf(p(.19f, .86f), p(.5f, .6f), p(.81f, .86f)))
        drawCircle(gold, h * .133f, p(.73f, .23f))
        drawLine(Ink, p(.688f, .224f), p(.717f, .261f), w * .017f, StrokeCap.Round)
        drawLine(Ink, p(.717f, .261f), p(.772f, .192f), w * .017f, StrokeCap.Round)
    }
}
