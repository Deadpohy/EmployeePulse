package ru.otklik.client

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun LazyListScope.surveyList(model: ClientModel, wide: Boolean) {
    if (model.managed) {
        item(key = "create") {
            val width = if (wide) Modifier else Modifier.fillMaxWidth()
            Primary("Создать опрос", { model.edit() }, width.padding(bottom = 14.dp), Icons.Outlined.Add)
        }
    }
    if (model.surveys.isEmpty() && model.busy == null && model.error == null) {
        item {
            EmptyState(
                "Опросов пока нет",
                if (model.managed) {
                    "Создайте первый опрос для команды."
                } else {
                    "Здесь появятся опросы, в которые вас пригласили."
                },
                Icons.Outlined.Poll,
            )
        }
    }
    items(model.surveys, key = { it.id }) { item ->
        Panel(
            Modifier.padding(bottom = 14.dp).clip(CardShape).clickable { model.openSurvey(item.id, model.managed) },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionRow {
                        when {
                            item.closed -> Tag("Завершён", Muted)
                            item.status == "DRAFT" -> Tag("Черновик", Muted)
                            item.hasResponded -> Tag("Вы ответили", Green)
                            model.managed -> Tag("Идёт сбор ответов", Green)
                            else -> Tag("Ждёт ответа")
                        }
                        Tag(item.privacy, Muted)
                    }
                    Title(item.title)
                    item.endsAt?.let { Subtitle((if (item.closed) "Срок опроса · " else "До ") + shortDate(it)) }
                }
                Icon(Icons.Outlined.ChevronRight, "Открыть", tint = Muted)
            }
        }
    }
    if (model.more) item(key = "more") { Secondary("Ещё опросы", { model.refresh(true) }) }
}

@Composable
private fun SurveyHeader(item: Survey) {
    ActionRow {
        Tag(item.privacy)
        if (item.closed) {
            Tag("Завершён", Muted)
        } else if (item.status == "DRAFT") {
            Tag("Черновик", Muted)
        } else {
            item.endsAt?.let { Tag("До " + shortDate(it), Green) }
        }
    }
    Title(item.title)
    if (item.description.isNotBlank()) Text(item.description, color = Ink)
}

@Composable
fun OverviewScreen(model: ClientModel) {
    val item = model.survey ?: return
    val enabled = model.busy == null
    Panel {
        SurveyHeader(item)
        if (item.status == "DRAFT") {
            val audience = if (item.audienceDepartmentIds.isEmpty()) {
                "Вся компания"
            } else {
                val names = model.departments.filter { it.id in item.audienceDepartmentIds }.map { it.name }
                if (names.isEmpty()) "Выбрано отделов: " + item.audienceDepartmentIds.size else names.joinToString()
            }
            Subtitle(audience + " · Срок в днях: " + item.durationDays)
            ActionRow {
                Primary("Опубликовать", { model.changeStatus("publish") }, enabled = enabled)
                Secondary("Изменить", { model.edit(item) }, Icons.Outlined.Edit)
            }
        }
        item.participation?.let { stats ->
            Text("Ответили ${stats.responded} из ${stats.invited}", fontWeight = FontWeight.SemiBold, color = Ink)
            LinearProgressIndicator(
                progress = { stats.responded.toFloat() / stats.invited.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth(),
                color = Green,
                trackColor = Line,
                drawStopIndicator = {},
            )
        }
        if (item.status == "ACTIVE") {
            Subtitle("Результаты откроются после завершения опроса.")
            Secondary("Завершить опрос", { model.changeStatus("close") })
        } else if (item.closed) {
            Primary("Посмотреть результаты", model::showResults, icon = Icons.Outlined.BarChart, enabled = enabled)
        }
    }
    if (item.closed) {
        Panel {
            Title("Итоги для участников")
            when {
                item.report != null -> Text(item.report.body, color = Ink)
                (item.participation?.responded ?: 0) < 5 -> Subtitle("Для публикации итогов нужно хотя бы 5 ответов.")
                else -> {
                    Field(
                        "Что изменится по итогам опроса",
                        model.report,
                        { model.report = it },
                        model.fields["body"],
                        lines = 4,
                        enabled = enabled,
                    )
                    Primary("Разослать итоги", model::publishReport, enabled = enabled)
                }
            }
        }
    }
    Panel {
        Title("Вопросы")
        item.questions.forEachIndexed { index, question ->
            Text("${index + 1}. ${question.text}", color = Ink, fontWeight = FontWeight.Medium)
            Subtitle(question.type.label + if (question.required) " · Обязательный" else " · По желанию")
            if (question.options.isNotEmpty()) Text(question.options.joinToString("  /  "), color = Muted)
        }
    }
}

@Composable
fun AnswerScreen(model: ClientModel) {
    val item = model.survey ?: return
    val enabled = item.editable && model.busy == null
    Panel {
        SurveyHeader(item)
        Subtitle(
            when {
                item.closed -> "Сбор ответов завершён. Участники получают доступ к результатам после публикации итогов."
                item.hasResponded && item.isAnonymous -> "Спасибо, вы уже ответили. Анонимные ответы нельзя изменить."
                item.hasResponded -> "Вы уже ответили. До окончания опроса можно обновить ответы."
                item.isAnonymous -> "Имя не сохраняется. Изменить ответы после отправки нельзя."
                else -> "Автор увидит ваше имя. До окончания опроса можно изменить ответы."
            },
        )
        if (item.closed) Primary("Посмотреть результаты", model::showResults, enabled = model.busy == null)
    }
    if (!item.editable && item.myAnswers == null) return
    item.questions.forEachIndexed { index, question ->
        val answer = model.answers[question.id] ?: Answer(question.id)
        Panel(Modifier.revealError(model, question.id.toString())) {
            Text("${index + 1}. ${question.text}", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Subtitle(if (question.required) "Обязательный вопрос" else "По желанию")
            AnswerInput(question, answer, enabled) { updated ->
                model.answers = if (updated.empty) {
                    model.answers - question.id
                } else {
                    model.answers + (question.id to updated)
                }
            }
            model.fields[question.id.toString()]?.let { Text(it, color = Danger) }
        }
    }
    if (item.editable) {
        Primary(if (item.hasResponded) "Обновить ответы" else "Отправить ответы", model::submit, enabled = enabled)
    }
}

@Composable
private fun AnswerInput(question: Question, answer: Answer, enabled: Boolean, change: (Answer) -> Unit) {
    when (question.type) {
        QuestionType.SCALE, QuestionType.ENPS -> {
            val range = if (question.type == QuestionType.SCALE) 1..5 else 0..10
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                range.forEach { score ->
                    val selected = answer.score == score
                    Box(
                        Modifier.size(46.dp).clip(Control).background(if (selected) Accent else Paper)
                            .border(1.dp, if (selected) Accent else Line, Control)
                            .clickable(enabled) { change(answer.copy(score = if (selected) null else score)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            score.toString(),
                            color = if (selected) Color.White else Ink,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        QuestionType.SINGLE_CHOICE, QuestionType.MULTIPLE_CHOICE -> {
            val multi = question.type == QuestionType.MULTIPLE_CHOICE
            if (multi) Subtitle("Можно выбрать несколько вариантов")
            val choices = answer.selectedOptions.orEmpty()
            question.options.forEachIndexed { index, option ->
                val selected = index in choices
                Row(
                    Modifier.fillMaxWidth().clip(Control).clickable(enabled) {
                        val updated = when {
                            selected -> choices - index
                            multi -> choices + index
                            else -> listOf(index)
                        }
                        change(answer.copy(selectedOptions = updated.sorted()))
                    }.heightIn(min = 46.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (multi) {
                        Checkbox(
                            selected,
                            null,
                            enabled = enabled,
                        )
                    } else {
                        RadioButton(selected, null, enabled = enabled)
                    }
                    Text(option, color = Ink)
                }
            }
        }
        QuestionType.TEXT -> Field(
            "Ваш ответ",
            answer.text.orEmpty(),
            { change(answer.copy(text = it)) },
            lines = 3,
            enabled = enabled,
        )
    }
}

@Composable
fun ResultsScreen(model: ClientModel) {
    val results = model.results ?: return
    Panel {
        Title(results.title)
        if (results.suppressed) {
            Subtitle("Результаты скрыты для защиты анонимности. Нужно хотя бы ${results.minGroupSize} ответов.")
        } else {
            Tag("Ответов: ${results.responseCount}", Green)
        }
    }
    if (results.suppressed) return
    results.questions.forEach { question ->
        Panel {
            Title(question.text)
            if (question.suppressed) {
                Subtitle("Меньше ${results.minGroupSize} ответов. Данные скрыты.")
            } else {
                question.average?.let { Tag("Средняя оценка  $it") }
                question.enps?.let {
                    Tag("eNPS  ${it.score}")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Subtitle("Сторонники · ${it.promoters}")
                        Subtitle("Нейтральные · ${it.passives}")
                        Subtitle("Критики · ${it.detractors}")
                    }
                }
                question.distribution?.forEach { Bar(it.value.toString(), it.count, question.answeredCount ?: 0) }
                question.options?.forEach { Bar(it.option, it.count, question.answeredCount ?: 0) }
                question.textAnswers?.forEach { Text("«$it»", color = Ink) }
            }
        }
    }
}

@Composable
private fun Bar(label: String, count: Int, total: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), color = Ink)
        LinearProgressIndicator(
            progress = { count.toFloat() / total.coerceAtLeast(1) },
            modifier = Modifier.weight(1.5f).height(7.dp),
            color = Accent,
            trackColor = Tint,
            drawStopIndicator = {},
        )
        Text(count.toString(), color = Ink, fontWeight = FontWeight.Bold)
    }
}
