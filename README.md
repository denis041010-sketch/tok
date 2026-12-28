# Tok 0.1

## Сборка APK через GitHub
1. Создайте репозиторий и загрузите содержимое папки Tok (включая скрытую .github) в его корень.
2. Вкладка Actions, workflow APK, Run workflow.
3. Скачайте артефакт tok-apk и распакуйте app-debug.apk.

## Локальная сборка (JDK 17, Android SDK 35, NDK, Gradle 8.11.1, Rust, cargo-ndk)
    cd rust-core
    cargo ndk -t arm64-v8a -t armeabi-v7a --platform 28 -o ../android/app/src/main/jniLibs build --release
    cd .. && gradle -p android assembleDebug

## Установка
    adb install -r app-debug.apk
Или откройте APK на телефоне и разрешите установку из этого источника.
Debug-подпись на GitHub каждый раз новая: перед обновлением удалите старую версию.
