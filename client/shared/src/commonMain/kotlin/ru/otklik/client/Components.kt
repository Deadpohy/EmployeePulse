package ru.otklik.client

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val CardShape = RoundedCornerShape(18.dp)
val Control = RoundedCornerShape(12.dp)

@Composable
fun Brand(light: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val winter = LocalAppearance.current.winter
        val tile = if (light && !winter) Color.White else ActionColor
        Box(Modifier.size(42.dp).background(tile, Control), contentAlignment = Alignment.Center) {
            Icon(
                Icons.Outlined.Email,
                null,
                tint = if (light && !winter) Accent else Color.White,
                modifier = Modifier.size(26.dp),
            )
            if (winter) {
                Holly(Modifier.align(Alignment.TopEnd))
            } else {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(5.dp).size(11.dp)
                        .background(Color(0xFFFFC45B), CircleShape).border(2.dp, tile, CircleShape),
                )
            }
        }
        Text(
            "Отклик",
            color = if (light) Color.White else Ink,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
        )
    }
}

@Composable
fun Primary(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    Button(
        onClick,
        modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = Control,
        colors = ButtonDefaults.buttonColors(containerColor = ActionColor, contentColor = Color.White),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Secondary(label: String, action: () -> Unit, icon: ImageVector? = null) {
    OutlinedButton(action, shape = Control, modifier = Modifier.heightIn(min = 46.dp)) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label)
    }
}

@Composable
fun RoundAction(label: String, icon: ImageVector, tint: Color = Muted, action: () -> Unit) {
    val background = if (tint == Color.White) Color(0x99082643) else Color.Transparent
    IconButton(onClick = action) {
        Icon(icon, label, Modifier.size(36.dp).background(background, CircleShape).padding(7.dp), tint = tint)
    }
}

@Composable
fun Initials(name: String, system: Boolean = false) {
    val index = name.sumOf { it.code } % 4
    val winter = LocalAppearance.current.winter
    val shades = listOf(Accent, if (winter) ActionColor else Green, Color(0xFF9A5122), Color(0xFF7551BC))
    val fills = listOf(Tint, if (winter) Color(0xFFFFE6EC) else Color(0xFFDCF4EB), Color(0xFFFFEBD9), Color(0xFFEFE6FF))
    Box(
        Modifier.size(44.dp).background(if (system) Accent else fills[index], CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (system) {
            Icon(Icons.Outlined.Poll, null, tint = Color.White, modifier = Modifier.size(24.dp))
        } else {
            Text(
                name.split(" ").take(2).mapNotNull { it.firstOrNull() }.joinToString("").uppercase(),
                color = shades[index],
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        }
    }
}

@Composable
fun Field(
    label: String,
    value: String,
    change: (String) -> Unit,
    error: String? = null,
    hint: String = "",
    lines: Int = 1,
    keyboard: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    masked: Boolean = false,
) {
    OutlinedTextField(
        value, change,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        placeholder = if (hint.isEmpty()) null else ({ Text(hint, color = Muted) }),
        trailingIcon = trailing,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        shape = Control,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Line,
            unfocusedLabelColor = Muted,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
        ),
        singleLine = lines == 1,
        minLines = lines,
        visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
    )
}

// Scroll once on submit so editing a field never pulls focus to the next error.
@Composable
fun Modifier.revealError(model: ClientModel, vararg fields: String): Modifier {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(model.validationAttempt) {
        val first = model.fields.keys.firstOrNull() ?: return@LaunchedEffect
        if (first in fields) {
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
    return bringIntoViewRequester(requester)
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(Color.White, CardShape).border(1.dp, Line, CardShape).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
fun Subtitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = Muted)
}

@Composable
fun Title(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Ink)
}

@Composable
fun Tag(label: String, color: Color = Accent) {
    Text(
        label,
        Modifier.background(color.copy(alpha = 0.09f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        color = color,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
fun EmptyState(title: String, detail: String, icon: ImageVector) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(70.dp).background(Tint, CircleShape).padding(18.dp), tint = Accent)
        Title(title)
        Text(detail, color = Muted, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun Feedback(model: ClientModel) {
    val busy = model.busy
    val error = model.error
    val message = busy ?: error ?: model.notice ?: return
    val color = when {
        busy != null -> Accent
        error != null -> Danger
        else -> Green
    }
    Row(
        Modifier.fillMaxWidth().background(color.copy(alpha = 0.08f), Control).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (busy != null) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(if (error != null) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle, null, tint = color)
        }
        Text(
            message,
            Modifier.weight(1f).heightIn(max = 110.dp).verticalScroll(rememberScrollState()),
            color = color,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (error != null && model.canRetry) TextButton({ model.retry() }) { Text("Повторить") }
    }
}

@Composable
fun ActionRow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
    }
}

private val months = listOf("янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")

fun shortDate(value: String?): String {
    if (value == null || value.length < 10) return ""
    val month = months.getOrNull((value.substring(5, 7).toIntOrNull() ?: 0) - 1) ?: return value
    return value.substring(8, 10).trimStart('0') + " " + month + " " + value.take(4)
}
