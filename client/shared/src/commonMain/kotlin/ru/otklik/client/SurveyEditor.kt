package ru.otklik.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun EditorScreen(model: ClientModel) {
    val editor = model.editor
    val enabled = model.busy == null
    val hr = model.profile?.user?.role == "HR"
    Panel(Modifier.revealError(model, "title", "description", "durationDays")) {
        Field(
            "Название опроса",
            editor.title,
            { model.editor = editor.copy(title = it) },
            model.fields["title"],
            "Например, Работа в команде",
            enabled = enabled,
        )
        Field(
            "Описание",
            editor.description,
            { model.editor = editor.copy(description = it) },
            model.fields["description"],
            lines = 2,
            enabled = enabled,
        )
        Field(
            "Срок в днях",
            editor.days,
            { model.editor = editor.copy(days = it) },
            model.fields["durationDays"],
            keyboard = KeyboardType.Number,
            enabled = enabled,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 14.dp)) {
                Text("Анонимный опрос", color = Ink, fontWeight = FontWeight.SemiBold)
                Subtitle(
                    if (editor.anonymous) "Ответы сохраняются без имени." else "У ответов будет видно имя сотрудника.",
                )
            }
            Switch(editor.anonymous, { model.editor = editor.copy(anonymous = it) }, enabled = enabled)
        }
    }
    Panel(Modifier.revealError(model, "audienceDepartmentIds")) {
        Title("Участники")
        Subtitle("Приглашения получат все сотрудники выбранных отделов, включая вложенные.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hr) {
                FilterChip(
                    editor.audience.isEmpty(),
                    { model.editor = editor.copy(audience = emptyList()) },
                    { Text("Вся компания") },
                    enabled = enabled,
                )
            }
            model.departments.forEach { department ->
                val selected = department.id in editor.audience
                FilterChip(selected, {
                    val updated = if (selected) editor.audience - department.id else editor.audience + department.id
                    model.editor = editor.copy(audience = updated)
                }, { Text(department.name) }, enabled = enabled)
            }
        }
        model.fields["audienceDepartmentIds"]?.let { Text(it, color = Danger) }
    }
    editor.questions.forEachIndexed { index, question ->
        fun update(next: Question) {
            model.editor = editor.copy(questions = editor.questions.toMutableList().apply { set(index, next) })
        }
        Panel(Modifier.revealError(model, "questions[$index].text", "questions[$index].options")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Title("Вопрос ${index + 1}", Modifier.weight(1f))
                if (editor.questions.size > 1) {
                    RoundAction("Удалить вопрос", Icons.Outlined.DeleteOutline) {
                        model.ask("Удалить вопрос?", "Текст вопроса и варианты ответа будут удалены.", "Удалить") {
                            model.editor =
                                editor.copy(questions = editor.questions.filterIndexed { i, _ -> i != index })
                        }
                    }
                }
            }
            Field(
                "Текст вопроса",
                question.text,
                { update(question.copy(text = it)) },
                model.fields["questions[$index].text"],
                lines = 2,
                enabled = enabled,
            )
            var showTypes by remember { mutableStateOf(false) }
            Box {
                Secondary(question.type.label, { if (enabled) showTypes = true }, Icons.Outlined.ExpandMore)
                DropdownMenu(showTypes, { showTypes = false }) {
                    QuestionType.entries.forEach { type ->
                        DropdownMenuItem(text = { Text(type.label) }, onClick = {
                            showTypes = false
                            update(
                                question.copy(
                                    type = type,
                                    options = if (type.choice) question.options else emptyList(),
                                ),
                            )
                        })
                    }
                }
            }
            if (question.type.choice) {
                Field(
                    "Варианты ответа",
                    question.options.joinToString("\n"),
                    { update(question.copy(options = it.split('\n'))) },
                    model.fields["questions[$index].options"],
                    hint = "Каждый вариант с новой строки",
                    lines = 3,
                    enabled = enabled,
                )
                Subtitle("По одному варианту на строку, от 2 до 20.")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(question.required, { update(question.copy(required = it)) }, enabled = enabled)
                Text("Обязательный вопрос", color = Ink)
            }
        }
    }
    model.fields["questions"]?.let { Text(it, color = Danger) }
    ActionRow {
        if (editor.questions.size < 30) {
            Secondary("Добавить вопрос", {
                if (enabled) model.editor = editor.copy(questions = editor.questions + Question())
            }, Icons.Outlined.Add)
        }
        Primary("Сохранить черновик", model::save, enabled = enabled)
    }
}
