package ru.otklik.client

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.painterResource
import ru.otklik.client.resources.Res
import ru.otklik.client.resources.winter_holly
import ru.otklik.client.resources.winter_lights
import ru.otklik.client.resources.winter_post
import ru.otklik.client.resources.winter_village
import kotlin.random.Random

private val Gold = Color(0xFFFFDB7B)

private fun Modifier.winterSky() = drawWithCache {
    val sky = Brush.verticalGradient(listOf(Color(0xFF0B2542), Color(0xFF0E4867), Color(0xFF0B8488)))
    val random = Random(2027)
    val area = size.width * size.height / (density * density)
    val stars = List((area / 2200).toInt().coerceAtMost(400)) {
        Offset(random.nextFloat() * size.width, random.nextFloat() * size.height)
    }
    onDrawBehind {
        drawRect(sky)
        stars.forEachIndexed { index, center ->
            drawCircle(Color.White, (0.6f + index % 4 * 0.35f).dp.toPx(), center, alpha = 0.5f)
        }
    }
}

@Composable
fun Holly(modifier: Modifier) {
    Image(painterResource(Res.drawable.winter_holly), null, modifier.offset(8.dp, (-6).dp).size(28.dp, 21.dp))
}

@Composable
fun ThemeSwitch(modifier: Modifier = Modifier, light: Boolean = false) {
    val appearance = LocalAppearance.current
    val color = if (light) Color.White else Accent
    TextButton(onClick = appearance::toggle, modifier = modifier) {
        Icon(appearance.switchIcon, null, Modifier.size(20.dp), tint = if (light) Gold else color)
        Spacer(Modifier.width(7.dp))
        Text(appearance.switchLabel, color = color)
    }
}

@Composable
fun WinterGreeting(modifier: Modifier, wide: Boolean, compact: Boolean) {
    Column(
        modifier.winterSky(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painterResource(Res.drawable.winter_lights),
            null,
            Modifier.fillMaxWidth().height(if (wide && !compact) 78.dp else 46.dp),
            contentScale = ContentScale.FillBounds,
        )
        if (wide) {
            Spacer(Modifier.weight(1f))
            Brand(light = true)
            Spacer(Modifier.height(if (compact) 8.dp else 24.dp))
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Brand(light = true)
                Spacer(Modifier.weight(1f))
                ThemeSwitch(light = true)
            }
        }
        Text(
            "С Новым годом!",
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            color = Gold,
            fontWeight = FontWeight.Bold,
            fontSize = if (wide && !compact) 42.sp else 26.sp,
            lineHeight = if (wide && !compact) 50.sp else 32.sp,
            textAlign = TextAlign.Center,
        )
        if (wide && !compact) {
            Text(
                "Пусть хорошие новости приходят чаще.",
                Modifier.padding(horizontal = 24.dp),
                color = Color.White,
                fontSize = 17.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
        }
        BoxWithConstraints(Modifier.fillMaxWidth().then(if (wide) Modifier.weight(6f).wrapContentHeight(Alignment.Bottom) else Modifier)) {
            val height = when {
                wide -> maxWidth * 0.65f
                compact -> 122.dp
                else -> minOf(maxWidth * 0.62f, 340.dp)
            }
            Image(
                painterResource(Res.drawable.winter_post),
                null,
                Modifier.fillMaxWidth().height(height),
                contentScale = ContentScale.Crop,
                alignment = Alignment.BottomCenter,
            )
        }
    }
}

@Composable
fun ToolbarFrame(wide: Boolean, content: @Composable RowScope.() -> Unit) {
    val winter = LocalAppearance.current.winter
    val frame = if (winter) Modifier.clip(CardShape).winterSky() else Modifier
    Box(Modifier.fillMaxWidth().padding(top = if (wide) 18.dp else 8.dp, bottom = 6.dp).then(frame)) {
        if (winter) {
            Image(
                painterResource(Res.drawable.winter_village),
                null,
                Modifier.align(Alignment.BottomEnd).width(if (wide) 378.dp else 145.dp),
                contentScale = ContentScale.FillWidth,
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.horizontalGradient(.82f to Color.Transparent, 1f to Color(0xDA092A44)),
                ),
            )
        }
        Row(
            Modifier.fillMaxWidth()
                .padding(start = if (winter) 14.dp else 0.dp, end = if (winter) 6.dp else 0.dp)
                .heightIn(min = if (winter && wide) 84.dp else if (winter) 72.dp else 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
