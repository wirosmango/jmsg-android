# jmsg for Android

Нативный клиент jmsg для Android.

## Requirements

- Android Studio с установленным Android SDK Platform 37.2
- JDK 17 и новее

## Build

Откройте директорию в Android Studio, либо ручками в терминале (macOS/Linux):

```bash
./gradlew assembleDebug
```

На Windows:

```bat
gradlew.bat assembleDebug
```

APK файл сохранится в:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Для распространяемых apk настройте ключи подписи и выполните `assembleRelease`.

