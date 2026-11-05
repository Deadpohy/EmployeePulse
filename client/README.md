# Клиент «Отклика» (Android)

Пока это каркас Android-приложения на Jetpack Compose: тема, нижняя навигация с вкладками «Почта», «Опросы» и «Обращения» и экраны-заглушки. Работа с API сервера будет на следующем этапе.

- Откройте в Android Studio папку `client/`, а не корень репозитория. Нужна версия Android Studio с поддержкой AGP 9.3 и Android SDK 37.
- Запустите конфигурацию `app` на эмуляторе.
- Эмулятор видит сервер на вашем компьютере по адресу `10.0.2.2:8080`. Этот адрес уже прописан в `BuildConfig.API_BASE_URL`, а HTTP к нему разрешён в `res/xml/network_security_config.xml`.

Версии библиотек лежат в [`gradle/libs.versions.toml`](gradle/libs.versions.toml). С AGP 9 Kotlin встроен в Android-плагин, поэтому плагин `org.jetbrains.kotlin.android` не подключается, а версия Kotlin фиксируется в корневом `build.gradle.kts`.
