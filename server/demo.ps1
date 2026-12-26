param(
    [string]$BaseUrl = 'http://localhost:8080/api/v1',
    [string]$DemoPassword = 'demo-password'
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
$http = [System.Net.Http.HttpClient]::new()
$script:failures = 0

function Invoke-Api([string]$Method, [string]$Path, [string]$Token, [string]$Body) {
    $request = [System.Net.Http.HttpRequestMessage]::new([System.Net.Http.HttpMethod]::new($Method), $BaseUrl + $Path)
    if ($Token) {
        $request.Headers.Authorization = [System.Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer', $Token)
    }
    if ($Body) {
        $request.Content = [System.Net.Http.StringContent]::new($Body, [System.Text.Encoding]::UTF8, 'application/json')
    }
    $response = $http.SendAsync($request).GetAwaiter().GetResult()
    $text = [System.Text.Encoding]::UTF8.GetString($response.Content.ReadAsByteArrayAsync().GetAwaiter().GetResult())
    $data = $null
    if ($text) { $data = ConvertFrom-Json -InputObject $text }
    [pscustomobject]@{ Status = [int]$response.StatusCode; Data = $data }
}

function Step([string]$Title) {
    Write-Host ''
    Write-Host $Title -ForegroundColor Cyan
}

function Check([string]$Title, [bool]$Ok, [string]$Details = '') {
    if ($Ok) {
        Write-Host "  [OK]   $Title" -ForegroundColor Green
    } else {
        $script:failures++
        Write-Host "  [FAIL] $Title $Details" -ForegroundColor Red
    }
}

function Check-Status([string]$Title, $Response, [int]$Status, [string]$Code = '') {
    $ok = ($Response.Status -eq $Status) -and (-not $Code -or $Response.Data.code -eq $Code)
    $actual = "$($Response.Status) $($Response.Data.code) $($Response.Data.message)".Trim()
    Check $Title $ok "(ожидали $Status $Code, пришло $actual)"
}

function Stop-Demo([string]$Reason) {
    Write-Host ''
    Write-Host "Дальше проверять нельзя: $Reason" -ForegroundColor Red
    exit 1
}

function Login([string]$Email) {
    $body = @{ email = $Email; password = $DemoPassword } | ConvertTo-Json -Compress
    $r = Invoke-Api POST '/auth/login' '' $body
    if ($r.Status -ne 200) { Stop-Demo "не удалось войти как $Email ($($r.Status) $($r.Data.code))" }
    $r.Data.accessToken
}

function Inbox-Subjects([string]$Token) {
    @((Invoke-Api GET '/mail/folders/inbox/messages?limit=100' $Token).Data.items | ForEach-Object { $_.subject })
}


function Wait-InboxSubject([string]$Token, [string]$Subject) {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    do {
        if ((Inbox-Subjects $Token) -contains $Subject) { return $true }
        Start-Sleep -Milliseconds 250
    } while ($timer.Elapsed.TotalSeconds -lt 30)
    return $false
}

Step '1. Сервер и вход'
try {
    $health = Invoke-Api GET '/health'
} catch {
    Write-Host "Сервер не отвечает по адресу $BaseUrl. Запустите его в другом окне: docker compose up --build" -ForegroundColor Red
    exit 1
}
Check-Status 'GET /health отвечает 200' $health 200
Check 'статус UP' ($health.Data.status -eq 'UP')
Check-Status 'без токена /me отвечает 401' (Invoke-Api GET '/me') 401 'UNAUTHORIZED'
Check-Status 'с неверным паролем вход отвечает 401' (Invoke-Api POST '/auth/login' '' '{"email": "hr@otklik.local", "password": "wrong"}') 401

$hr = Login 'hr@otklik.local'
$dev1 = Login 'dev1@otklik.local'
Check 'HR и dev1 вошли и получили токены' ($hr -and $dev1)

$departments = (Invoke-Api GET '/departments' $hr).Data
$dev = $departments | Where-Object { $_.name -eq 'Разработка' } | Select-Object -First 1
$backend = $departments | Where-Object { $_.name -eq 'Бэкенд' } | Select-Object -First 1
if (-not $dev -or -not $backend) { Stop-Demo 'в оргструктуре нет отделов «Разработка» и «Бэкенд». Проверьте, что в .env стоит SEED_DEMO_DATA=true' }
Check 'в оргструктуре есть «Разработка» и вложенный в неё «Бэкенд»' ($backend.parentId -eq $dev.id)

Step '2. Черновик опроса'
$title = "Нагрузка в октябре, проверка $(Get-Date -Format 'HH:mm:ss')"
$surveyFields = @"
  "title": "$title",
  "description": "Пара минут, чтобы понять, как вам работается",
  "isAnonymous": true,
  "durationDays": 7,
  "audienceDepartmentIds": [$($dev.id)],
  "questions": [
    {"type": "SCALE", "text": "Оцените нагрузку от 1 до 5"},
    {"type": "ENPS", "text": "Порекомендуете ли вы компанию друзьям?"},
    {"type": "MULTIPLE_CHOICE", "text": "Что улучшить?", "required": false, "options": ["Процессы", "Офис", "Обучение"]},
    {"type": "TEXT", "text": "Комментарий", "required": false}
  ]
"@

$invalid = Invoke-Api POST '/surveys' $hr '{"title": "", "isAnonymous": true, "durationDays": 99, "questions": [{"type": "SINGLE_CHOICE", "text": "Да или нет?", "options": ["Да"]}]}'
Check-Status 'неверный опрос отклонён с 400' $invalid 400 'VALIDATION_FAILED'
$fields = @($invalid.Data.details | ForEach-Object { $_.field })
Check "все ошибки пришли сразу, по полям: $($fields -join ', ')" (($fields -contains 'title') -and ($fields -contains 'durationDays') -and ($fields -contains 'questions[0].options'))

Check-Status 'рядовой сотрудник не может создать опрос: 403' (Invoke-Api POST '/surveys' $dev1 "{$surveyFields}") 403 'AUDIENCE_FORBIDDEN'

$created = Invoke-Api POST '/surveys' $hr "{$surveyFields}"
Check-Status 'HR создал черновик: 201' $created 201
if ($created.Status -ne 201) { Stop-Demo 'черновик не создан' }
$surveyId = $created.Data.id
$version = $created.Data.version
Check 'статус DRAFT, 4 вопроса' (($created.Data.status -eq 'DRAFT') -and ($created.Data.questions.Count -eq 4))

$updated = Invoke-Api PUT "/surveys/$surveyId" $hr "{""version"": $version, $surveyFields}"
Check-Status 'правка с актуальной версией: 200' $updated 200
Check "версия выросла с $version до $($updated.Data.version)" ($updated.Data.version -eq $version + 1)
Check-Status 'правка со старой версией: 409' (Invoke-Api PUT "/surveys/$surveyId" $hr "{""version"": $version, $surveyFields}") 409 'VERSION_CONFLICT'

$current = if ($updated.Status -eq 200) { $updated.Data } else { $created.Data }
$questions = $current.questions | Sort-Object position
$q1 = $questions[0].id
$q2 = $questions[1].id
$q3 = $questions[2].id

Step '3. Публикация и приглашения'
$published = Invoke-Api POST "/surveys/$surveyId/publish" $hr
Check-Status 'опрос опубликован: 200' $published 200
Check "статус ACTIVE, приглашено $($published.Data.participation.invited) человек (ожидаем 8: «Разработка» вместе с «Бэкендом»)" (($published.Data.status -eq 'ACTIVE') -and ($published.Data.participation.invited -eq 8))
Check-Status 'повторная публикация: 409' (Invoke-Api POST "/surveys/$surveyId/publish" $hr) 409 'SURVEY_NOT_DRAFT'
Check 'у dev1 во «Входящих» приглашение' (Wait-InboxSubject $dev1 "Опрос: $title")

$form = Invoke-Api GET "/surveys/$surveyId/form" $dev1
Check-Status 'dev1 открыл форму: 200' $form 200
Check 'в форме 4 вопроса, ответа ещё нет' (($form.Data.questions.Count -eq 4) -and (-not $form.Data.hasResponded))
Check-Status 'сотрудник продаж опрос не видит: 404' (Invoke-Api GET "/surveys/$surveyId/form" (Login 'sales1@otklik.local')) 404 'SURVEY_NOT_FOUND'

Step '4. Ответы'
$answers = [ordered]@{
    'dev.lead@otklik.local' = @(5, 10, 0)
    'dev1@otklik.local'     = @(4, 9, 0)
    'dev2@otklik.local'     = @(4, 8, 1)
    'dev3@otklik.local'     = @(3, 7, 0)
    'dev4@otklik.local'     = @(5, 3, 2)
    'dev5@otklik.local'     = @(2, 10, 0)
}
foreach ($email in $answers.Keys) {
    $a = $answers[$email]
    $body = "{""answers"": [{""questionId"": $q1, ""score"": $($a[0])}, {""questionId"": $q2, ""score"": $($a[1])}, {""questionId"": $q3, ""selectedOptions"": [$($a[2])]}]}"
    Check-Status "$email ответил: 201" (Invoke-Api PUT "/surveys/$surveyId/my-response" (Login $email) $body) 201
}
$again = "{""answers"": [{""questionId"": $q1, ""score"": 1}, {""questionId"": $q2, ""score"": 1}]}"
Check-Status 'повторный анонимный ответ: 409' (Invoke-Api PUT "/surveys/$surveyId/my-response" $dev1 $again) 409 'ALREADY_RESPONDED'
Check-Status 'пока опрос идёт, результатов нет даже у HR: 409' (Invoke-Api GET "/surveys/$surveyId/results" $hr) 409 'RESULTS_NOT_AVAILABLE'

Step '5. Завершение и результаты'
$closed = Invoke-Api POST "/surveys/$surveyId/close" $hr
Check-Status 'HR завершил опрос досрочно: 200' $closed 200
Check 'статус CLOSED' ($closed.Data.status -eq 'CLOSED')

$results = Invoke-Api GET "/surveys/$surveyId/results" $hr
Check-Status 'HR получил результаты: 200' $results 200
$r = $results.Data
Check 'ответов 6, приглашено 8, ответили 6' (($r.responseCount -eq 6) -and ($r.participation.invited -eq 8) -and ($r.participation.responded -eq 6))
$scale = $r.questions | Where-Object { $_.questionId -eq $q1 }
Check "средняя нагрузка $($scale.average) (ожидаем 3.83)" ([math]::Abs($scale.average - 3.83) -lt 0.001)
$enps = ($r.questions | Where-Object { $_.questionId -eq $q2 }).enps
Check "eNPS $($enps.score): промоутеров $($enps.promoters), нейтральных $($enps.passives), критиков $($enps.detractors) (ожидаем 33: 3, 2, 1)" (($enps.score -eq 33) -and ($enps.promoters -eq 3) -and ($enps.passives -eq 2) -and ($enps.detractors -eq 1))
$processes = ($r.questions | Where-Object { $_.questionId -eq $q3 }).options | Where-Object { $_.option -eq 'Процессы' }
Check "«Процессы» выбрали $($processes.count) из 6 (ожидаем 4)" ($processes.count -eq 4)
$comment = $r.questions | Where-Object { $_.type -eq 'TEXT' }
Check 'текстовый вопрос без ответов скрыт' ($comment.suppressed -eq $true)

$slice = Invoke-Api GET "/surveys/$surveyId/results?departmentId=$($backend.id)" $hr
Check-Status 'срез по «Бэкенду»: 200' $slice 200
Check 'в «Бэкенде» меньше 5 ответов, поэтому цифры скрыты' (($slice.Data.suppressed -eq $true) -and ($null -eq $slice.Data.responseCount))
Check-Status 'участник до публикации итогов результатов не видит: 403' (Invoke-Api GET "/surveys/$surveyId/results" $dev1) 403 'RESULTS_NOT_PUBLISHED'

Step '6. Итоги для участников'
$reportBody = '{"body": "Нагрузка выросла из-за релиза. С ноября вводим дежурства по очереди."}'
Check-Status 'HR опубликовал итоги: 201' (Invoke-Api POST "/surveys/$surveyId/report" $hr $reportBody) 201
Check-Status 'вторые итоги: 409' (Invoke-Api POST "/surveys/$surveyId/report" $hr $reportBody) 409 'REPORT_ALREADY_PUBLISHED'
Check 'итоги пришли dev1 письмом' (Wait-InboxSubject $dev1 "Итоги опроса «$title»")
$visible = Invoke-Api GET "/surveys/$surveyId/results" $dev1
Check-Status 'теперь dev1 видит результаты: 200' $visible 200
Check 'у dev1 те же 6 ответов' ($visible.Data.responseCount -eq 6)

Step '7. Почта'
$dev2 = Login 'dev2@otklik.local'
$subject = "Дежурства, $(Get-Date -Format 'HH:mm:ss')"
$sent = Invoke-Api POST '/mail/messages' $dev1 "{""to"": [""dev2@otklik.local""], ""cc"": [""dev.lead@otklik.local""], ""subject"": ""$subject"", ""body"": ""Предлагаю составить график на ноябрь""}"
Check-Status 'dev1 отправил письмо dev2 с копией руководителю: 201' $sent 201
Check 'письмо пришло dev2' ((Inbox-Subjects $dev2) -contains $subject)
Check 'копия пришла руководителю' ((Inbox-Subjects (Login 'dev.lead@otklik.local')) -contains $subject)
$reply = Invoke-Api POST '/mail/messages' $dev2 "{""to"": [""dev1@otklik.local""], ""subject"": ""Re: $subject"", ""body"": ""Давай, я начну"", ""replyToMessageId"": $($sent.Data.id)}"
Check-Status 'dev2 ответил: 201' $reply 201
$thread = @((Invoke-Api GET "/mail/messages/$($sent.Data.id)/thread" $dev1).Data)
Check "в цепочке у dev1 $($thread.Count) письма (ожидаем 2)" ($thread.Count -eq 2)
$ghost = Invoke-Api POST '/mail/messages' $dev1 '{"to": ["ghost@otklik.local"], "subject": "Привет", "body": "Есть кто?"}'
Check-Status 'письмо на несуществующий адрес: 400' $ghost 400 'VALIDATION_FAILED'
Check 'ошибка указывает на поле to[0]' ((@($ghost.Data.details | ForEach-Object { $_.field })) -contains 'to[0]')

Write-Host ''
if ($script:failures -eq 0) {
    Write-Host 'Все проверки пройдены' -ForegroundColor Green
    exit 0
}
Write-Host "Не прошло проверок: $($script:failures)" -ForegroundColor Red
exit 1
