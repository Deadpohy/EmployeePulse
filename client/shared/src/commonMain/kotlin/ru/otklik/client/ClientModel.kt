package ru.otklik.client

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class ClientModel(defaultAddress: String) {
    private val api = OtklikApi()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stack by mutableStateOf(listOf(Screen.LOGIN))
    val screen get() = stack.last()
    val canGoBack get() = stack.size > 1 || confirmation != null
    val inSurveys get() = stack.first() == Screen.SURVEYS

    var server by mutableStateOf(defaultAddress)
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var profile by mutableStateOf<Profile?>(null)
        private set
    var folder by mutableStateOf(Folder.INBOX)
        private set
    var counts by mutableStateOf(listOf<FolderCount>())
        private set
    var letters by mutableStateOf(listOf<Letter>())
        private set
    var letter by mutableStateOf<Letter?>(null)
        private set
    var thread by mutableStateOf(listOf<Letter>())
        private set
    var mail by mutableStateOf(MailForm())
    var managed by mutableStateOf(false)
        private set
    var surveys by mutableStateOf(listOf<Survey>())
        private set
    var survey by mutableStateOf<Survey?>(null)
        private set
    var departments by mutableStateOf(listOf<Department>())
        private set
    var editor by mutableStateOf(Editor())
    var answers by mutableStateOf(mapOf<Long, Answer>())
    var results by mutableStateOf<Results?>(null)
        private set
    var report by mutableStateOf("")
    var more by mutableStateOf(false)
        private set
    var confirmation by mutableStateOf<Confirmation?>(null)
    var busy by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
    private var requestError by mutableStateOf<String?>(null)
    private var serverFields by mutableStateOf(mapOf<String, String>())
    private var rejectedMail by mutableStateOf<MailForm?>(null)
    private var validating by mutableStateOf(false)
    var validationAttempt by mutableIntStateOf(0)
        private set
    val fields by derivedStateOf {
        when {
            rejectedMail != null && rejectedMail != mail -> mail.problems()
            !validating -> serverFields
            screen == Screen.LOGIN -> loginProblems(server, email, password)
            screen == Screen.WRITE -> mail.problems()
            screen == Screen.EDITOR -> editor.problems(profile?.user?.role == "HR")
            screen == Screen.FORM -> answerProblems(survey?.questions.orEmpty(), answers)
            screen == Screen.OVERVIEW && (report.isBlank() || report.length > 10_000) ->
                mapOf("body" to "Введите от 1 до 10 000 символов")
            else -> emptyMap()
        }
    }
    val error: String?
        get() = when {
            rejectedMail != null && rejectedMail != mail -> null
            validating && fields.isNotEmpty() -> "Проверьте выделенные поля."
            else -> requestError
        }
    var expired by mutableStateOf(false)
        private set
    private var retryRead: (() -> Unit)? = null
    val canRetry get() = !expired && retryRead != null

    fun close() {
        scope.cancel()
        api.close()
    }

    private fun clearFeedback() {
        requestError = null
        validating = false
        rejectedMail = null
        serverFields = emptyMap()
        notice = null
        retryRead = null
    }

    private fun request(label: String, retry: (() -> Unit)? = null, action: suspend () -> Unit) {
        if (busy != null || confirmation != null) return
        clearFeedback()
        busy = label
        scope.launch {
            try {
                action()
            } catch (e: RequestFailure) {
                if (e.expired && profile != null) expired = true
                if (screen == Screen.WRITE && e.fields.isNotEmpty()) rejectedMail = mail
                serverFields = e.fields.mapKeys { (field, _) ->
                    if (screen == Screen.WRITE) field.substringBefore('[') else field
                }
                val hint = when {
                    e.uncertain -> " Результат неизвестен. Проверьте его перед повторной отправкой."
                    notice != null && retryRead != null -> " Список не обновился."
                    else -> ""
                }
                requestError = listOfNotNull(notice, e.message + hint).joinToString(". ")
                if (retry != null) retryRead = retry
            } finally {
                busy = null
            }
        }
    }

    fun retry() = retryRead?.invoke()

    private fun validate(): Boolean {
        clearFeedback()
        validating = true
        if (fields.isEmpty()) return true
        validationAttempt++
        return false
    }

    fun ask(title: String, description: String, action: String, accept: () -> Unit) {
        if (busy == null && confirmation == null) confirmation = Confirmation(title, description, action, accept)
    }

    fun confirm() {
        val dialog = confirmation ?: return
        confirmation = null
        if (busy == null) dialog.accept()
    }

    fun localNetworkDenied() {
        clearFeedback()
        requestError = "Разрешите доступ к локальной сети в настройках Android или смените адрес API."
    }

    fun login() {
        if (busy != null || !validate()) return
        request("Входим в Отклик…") {
            val user = api.login(server, email, password)
            profile = user
            password = ""
            stack = listOf(Screen.MAIL)
            loadList()
        }
    }

    fun renewSession() {
        val user = profile?.user ?: return
        if (!expired || password.isEmpty()) return
        request("Входим в Отклик…") {
            val current = api.login(server, user.email, password)
            if (current.user.id != user.id) {
                api.logout()
                throw RequestFailure("Аккаунт изменился. Выйдите и войдите заново.")
            }
            profile = current
            password = ""
            expired = false
            notice = "Вход выполнен. Можно продолжить работу."
        }
    }

    fun signOut() {
        if (busy != null) return
        api.logout()
        profile = null
        stack = listOf(Screen.LOGIN)
        password = ""
        letter = null
        mail = MailForm()
        letters = emptyList()
        counts = emptyList()
        thread = emptyList()
        surveys = emptyList()
        survey = null
        results = null
        departments = emptyList()
        answers = emptyMap()
        report = ""
        editor = Editor()
        folder = Folder.INBOX
        managed = false
        more = false
        expired = false
        confirmation = null
        clearFeedback()
    }

    private fun navigate(action: () -> Unit) {
        if (busy != null) return
        val dirty = when (screen) {
            Screen.WRITE -> mail != MailForm()
            Screen.EDITOR -> editor != (survey?.takeIf { it.id == editor.id }?.editor() ?: Editor())
            Screen.FORM -> answers != survey?.myAnswers.orEmpty().associateBy { it.questionId }
            Screen.OVERVIEW -> report.isNotBlank()
            else -> false
        }
        if (dirty) {
            ask("Покинуть форму?", "Введённые изменения будут потеряны.", "Выйти из формы", action)
        } else {
            action()
        }
    }

    fun closeWindow(close: () -> Unit) = navigate(close)

    fun back() {
        if (confirmation != null) {
            confirmation = null
        } else if (stack.size > 1) {
            navigate {
                clearFeedback()
                stack = stack.dropLast(1)
            }
        }
    }

    fun mailbox(target: Folder) = navigate {
        folder = target
        stack = listOf(Screen.MAIL)
        letters = emptyList()
        more = false
        refresh()
    }

    fun polls(authored: Boolean) = navigate {
        managed = authored
        stack = listOf(Screen.SURVEYS)
        surveys = emptyList()
        more = false
        refresh()
    }

    fun refresh(append: Boolean = false) {
        request("Загружаем…", { refresh(append) }) {
            when (screen) {
                Screen.MAIL, Screen.SURVEYS -> loadList(append)
                Screen.OVERVIEW -> updateSurvey(api.overview(requireNotNull(survey).id))
                Screen.RESULTS -> results = api.results(requireNotNull(survey).id)
                Screen.LETTER -> loadLetter(requireNotNull(letter).id)
                else -> Unit
            }
        }
    }

    private suspend fun loadList(append: Boolean = false) {
        try {
            if (screen == Screen.MAIL) {
                coroutineScope {
                    val counters = async { api.folders() }
                    val previous = if (append) letters else emptyList()
                    val page = api.letters(folder, previous.size)
                    counts = counters.await()
                    letters = (previous + page.items).distinctBy { it.id }
                    more = letters.size < page.total && page.items.isNotEmpty()
                }
            } else {
                val previous = if (append) surveys else emptyList()
                val page = api.surveys(managed, previous.size)
                surveys = (previous + page.items).distinctBy { it.id }
                more = surveys.size < page.total && page.items.isNotEmpty()
            }
        } catch (e: RequestFailure) {
            retryRead = { refresh(append) }
            throw e
        }
    }

    private suspend fun loadLetter(id: Long) {
        val opened = api.open(id)
        val conversation = if (opened.from.email != null) api.thread(id) else listOf(opened)
        letter = opened
        thread = conversation
        val previous = letters.firstOrNull { it.id == id }
        if (previous != null && !previous.isRead) {
            counts = counts.map { if (it.folder == folder) it.copy(unread = (it.unread - 1).coerceAtLeast(0)) else it }
            letters = letters.map { if (it.id == id) it.copy(isRead = true) else it }
        }
    }

    fun openLetter(id: Long): Unit = request("Открываем письмо…", { openLetter(id) }) {
        loadLetter(id)
        stack = listOf(Screen.MAIL, Screen.LETTER)
    }

    fun write(reply: Letter? = null) = navigate {
        clearFeedback()
        mail = if (reply == null) {
            MailForm()
        } else {
            MailForm(
                to = reply.from.email.orEmpty(),
                subject = "Re: " + reply.subject.removePrefix("Re: "),
                replyTo = reply.id,
            )
        }
        stack = if (reply == null) listOf(stack.first(), Screen.WRITE) else stack + Screen.WRITE
    }

    fun send() {
        if (busy != null || !validate()) return
        ask("Отправить письмо?", "После отправки отозвать письмо нельзя.", "Отправить") {
            request("Отправляем письмо…") {
                api.send(mail.outgoing())
                mail = MailForm()
                folder = Folder.SENT
                letters = emptyList()
                stack = listOf(Screen.MAIL)
                notice = "Письмо отправлено"
                loadList()
            }
        }
    }

    fun star(item: Letter) = request("Обновляем отметку…") {
        api.update(item.id, MailChange(isStarred = !item.isStarred))
        letters = letters.map { if (it.id == item.id) it.copy(isStarred = !it.isStarred) else it }
        if (letter?.id == item.id) letter = item.copy(isStarred = !item.isStarred)
    }

    fun move(target: Folder?) {
        val item = letter ?: return
        val doMove = {
            request("Обновляем почту…") {
                if (target == null) api.delete(item.id) else api.update(item.id, MailChange(folder = target))
                stack = listOf(Screen.MAIL)
                letters = letters.filterNot { it.id == item.id }
                notice = target?.let { "Письмо перемещено в «${it.title}»" } ?: "Письмо удалено"
                loadList()
            }
        }
        if (target == null) {
            ask("Удалить навсегда?", "Восстановить эту копию письма будет невозможно.", "Удалить", doMove)
        } else {
            doMove()
        }
    }

    fun openSurvey(id: Long, overview: Boolean): Unit = request("Открываем опрос…", { openSurvey(id, overview) }) {
        val loaded = if (overview) api.overview(id) else api.form(id)
        if (overview && loaded.status == "DRAFT" && departments.isEmpty()) loadDepartments()
        updateSurvey(loaded)
        answers = loaded.myAnswers.orEmpty().associateBy { it.questionId }
        report = ""
        stack = stack + if (overview) Screen.OVERVIEW else Screen.FORM
    }

    private suspend fun loadDepartments() {
        val profile = requireNotNull(profile)
        departments = api.departments().filter { profile.user.role == "HR" || it.id in profile.managedDepartmentIds }
    }

    fun edit(draft: Survey? = null): Unit = request("Загружаем отделы…", { edit(draft) }) {
        loadDepartments()
        editor = draft?.editor() ?: Editor()
        stack = stack + Screen.EDITOR
    }

    private fun updateSurvey(updated: Survey) {
        survey = updated
        if (!inSurveys) return
        surveys = if (surveys.any { it.id == updated.id }) {
            surveys.map { if (it.id == updated.id) updated else it }
        } else {
            listOf(updated) + surveys
        }
    }

    fun save() {
        if (busy != null || !validate()) return
        request("Сохраняем черновик…") {
            updateSurvey(api.saveDraft(editor.id, editor.draft()))
            stack = listOf(Screen.SURVEYS, Screen.OVERVIEW)
            report = ""
            notice = "Черновик сохранён"
        }
    }

    fun changeStatus(action: String) {
        val item = survey ?: return
        val publish = action == "publish"
        ask(
            if (publish) "Опубликовать опрос?" else "Завершить опрос?",
            if (publish) {
                "Участники получат приглашения. Изменить вопросы и аудиторию уже не получится."
            } else {
                "Сбор ответов остановится для всех участников. Открыть опрос заново нельзя."
            },
            if (publish) "Опубликовать" else "Завершить",
        ) {
            request("Обновляем опрос…") {
                updateSurvey(api.transition(item.id, action))
                notice = if (publish) "Опрос опубликован. Приглашения поступят на почту." else "Опрос завершён"
            }
        }
    }

    fun submit() {
        val item = survey?.takeIf { it.editable } ?: return
        if (busy != null || !validate()) return
        ask(
            "Отправить ответы?",
            if (item.isAnonymous) {
                "Опрос анонимный. После отправки изменить ответы нельзя."
            } else {
                "Автор увидит ваше имя. Ответы можно изменить до завершения опроса."
            },
            "Отправить",
        ) {
            request("Сохраняем ответы…") {
                val submitted = answers.values.filterNot { it.empty }
                api.answer(item.id, submitted)
                val saved = if (item.isAnonymous) null else submitted
                updateSurvey(item.copy(hasResponded = true, myAnswers = saved))
                answers = saved.orEmpty().associateBy { it.questionId }
                notice = "Ответы сохранены"
            }
        }
    }

    fun showResults(): Unit = request("Загружаем результаты…", ::showResults) {
        results = api.results(requireNotNull(survey).id)
        stack = stack + Screen.RESULTS
    }

    fun publishReport() {
        val item = survey ?: return
        if (busy != null || !validate()) return
        ask(
            "Разослать итоги?",
            "Участники получат письмо и доступ к результатам. Итоги публикуются один раз.",
            "Опубликовать",
        ) {
            request("Публикуем итоги…") {
                val published = api.report(item.id, report.trim())
                updateSurvey(item.copy(report = published))
                report = ""
                notice = "Итоги опубликованы"
            }
        }
    }
}
