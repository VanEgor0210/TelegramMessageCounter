# Telegram Message Counter — Android

Нативное Android-приложение на Kotlin + Jetpack Compose.

## Получить APK

После добавления проекта GitHub Actions автоматически соберёт debug APK. Откройте вкладку **Actions**, выберите последний успешный запуск `Build Android APK`, затем скачайте артефакт **telegram-message-counter-debug-apk**. Внутри ZIP находится `app-debug.apk`.

## Сборка локально

1. Откройте папку проекта в Android Studio.
2. Дождитесь Gradle Sync (JDK 17, Android SDK 35).
3. Выполните `:app:assembleDebug`.
4. APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Использование

Экспортируйте историю группы из Telegram Desktop в JSON (машиночитаемый формат), затем выберите `result.json` в приложении. Приложение считает сообщения с `type: message` и группирует их по полю `from`; при отсутствии имени использует `from_id`. Обработка выполняется локально на устройстве.

Требования: Android 8.0 (API 26) или новее.