package ru.otklik.client

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun OtklikApp(
    model: ClientModel,
    appearance: Appearance = remember { Appearance() },
    onLogin: () -> Unit = model::login,
) {
    CompositionLocalProvider(LocalAppearance provides appearance) {
        MaterialTheme(colorScheme = if (appearance.winter) WinterColors else ClassicColors) {
            AppContent(model, onLogin)
        }
    }
}

@Composable
private fun AppContent(model: ClientModel, onLogin: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Paper).safeDrawingPadding().imePadding()) {
        val wide = maxWidth >= 820.dp
        val compact = maxHeight < 640.dp
        if (model.screen == Screen.LOGIN) {
            LoginScreen(model, wide, compact, onLogin)
        } else {
            Row(Modifier.fillMaxSize()) {
                if (wide) Sidebar(model, compact)
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        Modifier.widthIn(max = 920.dp).fillMaxWidth().weight(1f)
                            .padding(horizontal = if (wide) 32.dp else 16.dp),
                    ) {
                        Toolbar(model, wide)
                        if (!model.expired) Feedback(model)
                        key(model.inSurveys, model.folder, model.managed) {
                            val listState = rememberLazyListState()
                            if (model.screen == Screen.MAIL || model.screen == Screen.SURVEYS) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    state = listState,
                                    contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
                                ) {
                                    if (model.screen == Screen.MAIL) {
                                        mailbox(model, wide)
                                    } else {
                                        surveyList(model, wide)
                                    }
                                }
                            } else {
                                key(model.screen) { DetailScreen(model) }
                            }
                        }
                    }
                    if (!wide && model.screen in listOf(Screen.MAIL, Screen.SURVEYS)) BottomTabs(model)
                }
            }
        }
        if (model.expired && model.confirmation == null) {
            AlertDialog(
                onDismissRequest = {},
                title = { Title("Войдите снова") },
                text = {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Subtitle(model.profile?.user?.email.orEmpty())
                        Field(
                            "Пароль",
                            model.password,
                            { model.password = it },
                            masked = true,
                            keyboard = androidx.compose.ui.text.input.KeyboardType.Password,
                            enabled =
                            model.busy == null,
                        )
                        Feedback(model)
                    }
                },
                containerColor = Color.White,
                confirmButton = {
                    Primary(
                        "Войти",
                        model::renewSession,
                        enabled =
                        model.busy == null && model.password.isNotEmpty(),
                    )
                },
                dismissButton = { TextButton({ model.logoutDialog() }) { Text("Выйти") } },
            )
        }
        model.confirmation?.let { dialog ->
            AlertDialog(
                onDismissRequest = { model.confirmation = null },
                title = { Title(dialog.title) },
                text = { Text(dialog.description) },
                containerColor = Color.White,
                confirmButton = { Primary(dialog.action, model::confirm) },
                dismissButton = { TextButton({ model.confirmation = null }) { Text("Отмена") } },
            )
        }
    }
    LaunchedEffect(model.notice) {
        if (model.notice != null) {
            delay(5000)
            model.notice = null
        }
    }
}

@Composable
private fun DetailScreen(model: ClientModel) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (model.screen) {
            Screen.LETTER -> LetterScreen(model)
            Screen.WRITE -> WriteScreen(model)
            Screen.EDITOR -> EditorScreen(model)
            Screen.OVERVIEW -> OverviewScreen(model)
            Screen.FORM -> AnswerScreen(model)
            Screen.RESULTS -> ResultsScreen(model)
            Screen.LOGIN, Screen.MAIL, Screen.SURVEYS -> Unit
        }
    }
}

private fun ClientModel.logoutDialog() {
    ask(
        "Выйти из аккаунта?",
        "Для продолжения потребуется пароль. Несохранённые данные будут удалены.",
        "Выйти",
        ::signOut,
    )
}

val Folder.icon: ImageVector
    get() = when (this) {
        Folder.INBOX -> Icons.Outlined.Inbox
        Folder.SENT -> Icons.AutoMirrored.Outlined.Send
        Folder.ARCHIVE -> Icons.Outlined.Archive
        Folder.TRASH -> Icons.Outlined.DeleteOutline
    }

@Composable
private fun Sidebar(model: ClientModel, compact: Boolean) {
    val gap = if (compact) 4.dp else 18.dp
    val user = model.profile?.user ?: return
    Column(
        Modifier.width(242.dp).fillMaxHeight().background(Color.White).verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = if (compact) 4.dp else 26.dp),
    ) {
        if (!compact) {
            Box(Modifier.padding(start = 10.dp)) { Brand() }
            Spacer(Modifier.height(32.dp))
        }
        Primary("Написать", { model.write() }, Modifier.fillMaxWidth(), Icons.Outlined.Edit)
        Spacer(Modifier.height(if (compact) 4.dp else 22.dp))
        Folder.entries.forEach { folder ->
            SideItem(
                compact,
                folder.title,
                folder.icon,
                model.folder == folder && !model.inSurveys,
                model.counts.firstOrNull { it.folder == folder }?.unread ?: 0,
            ) { model.mailbox(folder) }
        }
        HorizontalDivider(Modifier.padding(vertical = gap), color = Line)
        SideItem(compact, "Мои опросы", Icons.Outlined.Poll, model.inSurveys && !model.managed) {
            model.polls(false)
        }
        if (model.profile?.canManage == true) {
            SideItem(compact, "Управление", Icons.AutoMirrored.Outlined.Assignment, model.inSurveys && model.managed) {
                model.polls(true)
            }
        }
        Spacer(Modifier.weight(1f))
        val appearance = LocalAppearance.current
        SideItem(compact, appearance.switchLabel, appearance.switchIcon, false, onClick = appearance::toggle)
        HorizontalDivider(Modifier.padding(vertical = gap), color = Line)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Initials(user.fullName)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    user.fullName,
                    color = Ink,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(user.email, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RoundAction("Выйти", Icons.AutoMirrored.Outlined.Logout) { model.logoutDialog() }
        }
    }
    VerticalDivider(color = Line)
}

@Composable
private fun SideItem(
    compact: Boolean,
    label: String,
    icon: ImageVector,
    active: Boolean,
    unread: Int = 0,
    onClick: () -> Unit,
) {
    val color = if (active) Accent else Muted
    Row(
        Modifier.fillMaxWidth().clip(Control).background(if (active) Tint else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = if (compact) 6.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(21.dp), tint = color)
        Text(
            label,
            Modifier.weight(1f),
            color = color,
            fontSize = 15.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        )
        if (unread > 0) Text(unread.toString(), color = Accent, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BottomTabs(model: ClientModel) {
    HorizontalDivider(color = Line)
    Row(Modifier.fillMaxWidth().background(Color.White).padding(vertical = 6.dp)) {
        fun selected(i: Int) = when {
            !model.inSurveys -> i == 0
            model.managed -> i == 2
            else -> i == 1
        }
        val tabs = listOf(
            "Почта" to Icons.Outlined.Email,
            "Опросы" to Icons.Outlined.Poll,
            "Управление" to Icons.AutoMirrored.Outlined.Assignment,
        )
        tabs.take(if (model.profile?.canManage == true) 3 else 2).forEachIndexed { index, (name, icon) ->
            val color = if (selected(index)) Accent else Muted
            Column(
                Modifier.weight(1f).clickable {
                    if (index == 0) model.mailbox(Folder.INBOX) else model.polls(index == 2)
                }.padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(icon, null, tint = color)
                Text(name, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun Toolbar(model: ClientModel, wide: Boolean) {
    val title = when (model.screen) {
        Screen.MAIL -> model.folder.title
        Screen.LETTER -> "Письмо"
        Screen.WRITE -> if (model.mail.replyTo == null) "Новое письмо" else "Ответ на письмо"
        Screen.SURVEYS -> if (model.managed) "Управление" else "Мои опросы"
        Screen.EDITOR -> if (model.editor.id == null) "Новый опрос" else "Правка опроса"
        Screen.OVERVIEW -> "Обзор опроса"
        Screen.FORM -> "Опрос"
        Screen.RESULTS -> "Результаты"
        Screen.LOGIN -> ""
    }
    val appearance = LocalAppearance.current
    val winter = appearance.winter
    val iconColor = if (winter) Color.White else Muted
    ToolbarFrame(wide) {
        if (model.screen !in listOf(Screen.MAIL, Screen.SURVEYS)) {
            RoundAction("Назад", Icons.AutoMirrored.Outlined.ArrowBack, iconColor) { model.back() }
        }
        Text(
            title,
            Modifier.weight(1f),
            fontSize = if (wide) 28.sp else 22.sp,
            lineHeight = if (wide) 34.sp else 27.sp,
            color = if (winter) Color.White else Ink,
            fontWeight = FontWeight.Bold,
        )
        if (model.screen in listOf(Screen.MAIL, Screen.LETTER, Screen.SURVEYS, Screen.OVERVIEW, Screen.RESULTS)) {
            RoundAction("Обновить", Icons.Outlined.Refresh, iconColor) { model.refresh() }
        }
        if (!wide && model.screen in listOf(Screen.MAIL, Screen.SURVEYS)) {
            var menu by remember { mutableStateOf(false) }
            Box {
                RoundAction("Аккаунт", Icons.Outlined.AccountCircle, iconColor) { menu = true }
                DropdownMenu(menu, { menu = false }) {
                    Text(
                        model.profile?.user?.fullName.orEmpty(),
                        Modifier.padding(horizontal = 16.dp),
                        fontWeight = FontWeight.Bold,
                    )
                    Subtitle(model.profile?.user?.email.orEmpty(), Modifier.padding(horizontal = 16.dp))
                    DropdownMenuItem(
                        text = { Text(appearance.switchLabel) },
                        leadingIcon = { Icon(appearance.switchIcon, null) },
                        onClick = {
                            menu = false
                            appearance.toggle()
                        },
                    )
                    DropdownMenuItem(text = { Text("Выйти из аккаунта") }, onClick = {
                        menu = false
                        model.logoutDialog()
                    })
                }
            }
        }
    }
}
