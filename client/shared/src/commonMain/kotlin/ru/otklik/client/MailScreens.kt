package ru.otklik.client

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun LazyListScope.mailbox(model: ClientModel, wide: Boolean) {
    if (!wide) item(key = "folders") { MailControls(model) }
    val letters = model.letters
    if (letters.isEmpty() && model.busy == null && model.error == null) {
        item {
            EmptyState(
                "Здесь пока нет писем",
                when (model.folder) {
                    Folder.INBOX -> "Здесь появятся письма коллег и приглашения в опросы."
                    Folder.SENT -> "Напишите коллеге, чтобы начать переписку."
                    Folder.TRASH -> "Письма в корзине хранятся 30 дней."
                    Folder.ARCHIVE -> "В архив можно переместить прочитанные письма."
                },
                model.folder.icon,
            )
        }
    }
    itemsIndexed(letters, key = { _, letter -> letter.id }, contentType = { _, _ -> "letter" }) { index, letter ->
        val corners = when {
            letters.size == 1 -> Modifier.clip(CardShape)
            index == 0 -> Modifier.clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            index == letters.lastIndex -> Modifier.clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))
            else -> Modifier
        }
        if (index > 0) HorizontalDivider(color = Line)
        LetterRow(model, letter, wide, corners)
    }
    if (model.more) {
        item(key = "more") {
            Box(Modifier.padding(top = 14.dp)) { Secondary("Ещё письма", { model.refresh(true) }) }
        }
    }
}

@Composable
private fun MailControls(model: ClientModel) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 540.dp) 2 else 4
        Column {
            Folder.entries.chunked(columns).forEach { group ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { folder ->
                        val unread = model.counts.firstOrNull { it.folder == folder }?.unread ?: 0
                        FilterChip(model.folder == folder, { model.mailbox(folder) }, {
                            val label = folder.title + if (unread > 0) "  $unread" else ""
                            Text(label, Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
    Primary("Написать", { model.write() }, Modifier.fillMaxWidth().padding(vertical = 14.dp), Icons.Outlined.Edit)
}

@Composable
private fun LetterRow(model: ClientModel, letter: Letter, wide: Boolean, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().background(Color.White).clickable { model.openLetter(letter.id) }
            .padding(start = if (wide) 20.dp else 12.dp, end = 4.dp, top = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Initials(letter.from.name, letter.from.email == null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!letter.isRead) Box(Modifier.size(8.dp).background(Accent, CircleShape))
                Text(
                    letter.from.name,
                    Modifier.weight(1f),
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = if (letter.isRead) FontWeight.Medium else FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val date = shortDate(letter.sentAt)
                Text(if (wide) date else date.substringBeforeLast(' '), color = Muted, fontSize = 12.sp)
            }
            Text(
                letter.subject.ifBlank { "Без темы" },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (letter.isRead) FontWeight.Normal else FontWeight.SemiBold,
                color = Ink,
            )
            if (letter.preview.isNotBlank()) {
                Text(
                    letter.preview,
                    maxLines = 1,
                    color = Muted,
                    style = MaterialTheme.typography.bodyMedium,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Star(letter) { model.star(letter) }
    }
}

@Composable
private fun Star(item: Letter, onClick: () -> Unit) {
    if (item.isStarred) {
        RoundAction("Снять отметку", Icons.Filled.Star, Color(0xFFD98B00), onClick)
    } else {
        RoundAction("Отметить важным", Icons.Outlined.StarOutline, Muted, onClick)
    }
}

@Composable
private fun LetterBody(letter: Letter) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Initials(letter.from.name, letter.from.email == null)
        Column(Modifier.weight(1f)) {
            Text(letter.from.name, color = Ink, fontWeight = FontWeight.SemiBold)
            letter.from.email?.let { Subtitle(it) }
            Subtitle(shortDate(letter.sentAt) + " · " + letter.sentAt.drop(11).take(5) + " UTC")
        }
    }
    listOf("Кому" to letter.to, "Копия" to letter.cc, "Скрытая копия" to letter.bcc).forEach { (label, people) ->
        if (people.isNotEmpty()) Subtitle("$label · " + people.joinToString { it.email ?: it.name })
    }
    if (letter.body.isNotEmpty()) {
        HorizontalDivider(color = Line)
        Text(letter.body, color = Ink, lineHeight = 24.sp)
    }
}

@Composable
fun LetterScreen(model: ClientModel) {
    val letter = model.letter ?: return
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Title(letter.subject.ifBlank { "Без темы" }, Modifier.weight(1f))
            Star(letter) { model.star(letter) }
        }
        LetterBody(letter)
        val mine = letter.from.email == model.profile?.user?.email
        letter.surveyId?.let { id ->
            val closed = letter.subject.endsWith("» завершён")
            val author = closed && model.profile?.canManage == true
            Primary(
                if (author) "Управлять опросом" else "Открыть опрос",
                { model.openSurvey(id, author) },
                icon = Icons.Outlined.Poll,
            )
        }
        ActionRow {
            if (!mine && letter.from.email != null) {
                Primary("Ответить", { model.write(letter) }, icon = Icons.AutoMirrored.Outlined.Reply)
            }
            if (letter.folder == Folder.ARCHIVE || letter.folder == Folder.TRASH) {
                Secondary("Восстановить", {
                    model.move(if (mine) Folder.SENT else Folder.INBOX)
                }, Icons.Outlined.Unarchive)
            } else {
                Secondary("В архив", { model.move(Folder.ARCHIVE) }, Icons.Outlined.Archive)
            }
            if (letter.folder == Folder.TRASH) {
                TextButton({ model.move(null) }) { Text("Удалить навсегда", color = Danger) }
            } else {
                Secondary("В корзину", { model.move(Folder.TRASH) }, Icons.Outlined.DeleteOutline)
            }
        }
    }
    if (model.thread.size > 1) {
        Title("Другие письма в цепочке")
        model.thread.filterNot { it.id == letter.id }.forEach { item ->
            Panel {
                LetterBody(item)
                TextButton({ model.openLetter(item.id) }) { Text("Открыть письмо") }
            }
        }
    }
}

@Composable
fun WriteScreen(model: ClientModel) {
    val mail = model.mail
    val enabled = model.busy == null
    var copies by rememberSaveable { mutableStateOf(mail.cc.isNotEmpty() || mail.bcc.isNotEmpty()) }
    Panel {
        Field(
            "Кому",
            mail.to,
            { model.mail = mail.copy(to = it) },
            model.fields["to"],
            "name@company.ru",
            keyboard = KeyboardType.Email,
            enabled = enabled,
        )
        Subtitle("Можно указать несколько адресов через запятую.")
        if (copies || model.fields.containsKey("cc") || model.fields.containsKey("bcc")) {
            Field("Копия", mail.cc, { model.mail = mail.copy(cc = it) }, model.fields["cc"], enabled = enabled)
            Field("Скрытая копия", mail.bcc, {
                model.mail = mail.copy(bcc = it)
            }, model.fields["bcc"], enabled = enabled)
        } else {
            TextButton({ copies = true }) { Text("Добавить копию или скрытую копию") }
        }
        Field("Тема", mail.subject, {
            model.mail = mail.copy(subject = it)
        }, model.fields["subject"], enabled = enabled)
        Field(
            "Текст письма",
            mail.body,
            { model.mail = mail.copy(body = it) },
            model.fields["body"],
            lines = 6,
            enabled = enabled,
        )
        Primary("Отправить письмо", model::send, icon = Icons.AutoMirrored.Outlined.Send, enabled = enabled)
    }
}
