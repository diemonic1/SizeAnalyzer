# Size Analyzer для Android

Анализ и очистка памяти телефона без рута (Kotlin + Jetpack Compose).

- Главная из 8 плиток: свободное место, категории, установочные файлы, самые большие файлы, редко используемые
  приложения, приложения с большим кешем, корзина, «реальное распределение» без пересечений.
- Списки файлов: открыть, выбрать удержанием, удалить навсегда.
- Страница приложений: размер, кеш, последний запуск, удаление, очистка кеша через системную страницу.
- Свои категории по расширению или по папке.

## Сборка
Нужен Unity 6000.0.70f1 с модулем Android (из него — JDK 17, Android SDK, Gradle 8.13); путь — в `local.env`
(шаблон `local.env.example`).

```
gradlew.bat testDebugUnitTest
gradlew.bat assembleDebug          # app\build\outputs\apk\debug\SizeAnalyzer_v1.0.<build>.apk
gradlew.bat installDebug
```

Карта файлов и правила — `CLAUDE.md`; проверка на телефоне — `docs/CHECKLIST.md`. Шрифты DM Sans / DM Mono — OFL
(`licenses/`), иконки — lucide (ISC).
