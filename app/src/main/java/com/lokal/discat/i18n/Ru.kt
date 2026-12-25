package com.lokal.discat.i18n

/**
 * Russian texts: English phrase → translation (a list of 3 forms for a plural key, see [I18n]).
 * Phrases Video Player has too are translated the same way.
 */
object Ru {
    val texts: Map<String, Any> = mapOf(
        // Plurals and common words
        "{n} file|{n} files" to listOf("{n} файл", "{n} файла", "{n} файлов"),
        "{n} day|{n} days" to listOf("{n} день", "{n} дня", "{n} дней"),
        "Counting…" to "Считаю…",
        "Scanning… {files}" to "Сканирую… {files}",
        "Cancel" to "Отмена",
        "Add" to "Добавить",
        "Delete" to "Удалить",
        "Allow" to "Разрешить",
        "Pull to refresh" to "Потяните, чтобы обновить",
        "Release to refresh" to "Отпустите, чтобы обновить",

        // Categories (data/Categories.kt Builtin, data/Analysis.kt OTHER_FILES)
        "Video" to "Видео",
        "Audio" to "Аудио",
        "Images" to "Изображения",
        "Installer files" to "Установочные файлы",
        "Documents" to "Документы",
        "Apps" to "Приложения",
        "System" to "Система",
        "Trash" to "Корзина",
        "Downloads" to "Загрузки",
        "Other files" to "Прочие файлы",
        "Category" to "Категория",

        // Main page
        "Storage" to "Память",
        "Free space" to "Свободное место",
        "free" to "свободно",
        "used" to "занято",
        "total" to "всего",
        "Categories" to "Категории",
        "“System” only has a size: these files are hidden from apps" to "У категории «Система» есть только размер: эти файлы приложениям не видны",
        "No installer files" to "Установочных файлов нет",
        "{files}: APK, XAPK and the like" to "{files}: APK, XAPK и подобные",
        "Biggest files" to "Самые большие файлы",
        "Recently added" to "Недавно добавленные",
        "No files" to "Файлов нет",
        "Rarely used apps" to "Редко используемые приложения",
        "None: every app was opened in the last {days}" to "Таких приложений нет: все запускались за последние {days}",
        "Not opened for more than {days}: {n}" to "Не запускались больше {days}: {n}",
        "{days} ago" to "{days} назад",
        "long ago" to "давно",
        "Apps with the biggest cache" to "Приложения с самым большим кешем",
        "No cache" to "Кеша нет",
        "The trash is empty" to "Корзина пуста",
        "{files} marked for deletion" to "{files} помечено на удаление",
        "Real distribution" to "Реальное распределение",
        "Every file is counted once; the rows add up to the used space ({size})." to
            "Каждый файл посчитан один раз, сумма строк равна занятому месту ({size}).",

        // History (ui/HistoryScreen.kt)
        "History" to "История",
        "{n} record|{n} records" to listOf("{n} запись", "{n} записи", "{n} записей"),
        "No records yet" to "Записей пока нет",
        "A record is added after every full scan, once a minute at most." to "Запись добавляется после каждого полного сканирования, не чаще раза в минуту.",

        // Duplicates (ui/DuplicatesScreen.kt, data/Duplicates.kt DupLevel)
        "Duplicates" to "Дубликаты",
        "No duplicates" to "Дубликатов нет",
        "Comparing files…" to "Сравниваю файлы…",
        "Comparing photos…" to "Сравниваю фото…",
        "{what} {done} of {total}" to "{what} {done} из {total}",
        "{groups}: this much can be freed" to "{groups}: столько можно освободить",
        "{n} group|{n} groups" to listOf("{n} группа", "{n} группы", "{n} групп"),
        "Select extra" to "Выбрать лишние",
        "Identical files match byte for byte. Photos are compared by look: re-saved, resized and burst shots. “Select extra” ticks all but one copy of every group: the oldest of identical files, the biggest of similar photos." to
            "Одинаковые файлы совпадают байт в байт. Фото сравниваются по виду: пересохранённые, уменьшенные, снятые серией. «Выбрать лишние» отмечает все копии, кроме одной в каждой группе: из одинаковых файлов остаётся самый старый, из похожих фото — самое большое.",
        "Groups with every copy selected: {n}. Nothing of them will be left." to "Групп, где выбраны все копии: {n}. От них ничего не останется.",
        "extra {size}" to "лишнее {size}",
        "Keep" to "Оставить",
        "Identical files" to "Одинаковые файлы",
        "Almost identical photos" to "Почти одинаковые фото",
        "Very similar photos" to "Очень похожие фото",
        "Similar photos" to "Похожие фото",

        // File lists
        "Selected: {n}" to "Выбрано: {n}",
        "Select all" to "Выбрать все",
        "Deselect all" to "Отменить все",
        "Files deleted in the gallery and other apps show up here." to "Здесь появляются файлы, удалённые в галерее и других приложениях.",
        "Delete {files}?" to "Удалить {files}?",
        "Empty" to "Очистить",
        "Could not open the trash of My Files" to "Не удалось открыть корзину «Моих файлов»",
        "Empty the trash?" to "Очистить корзину?",
        "and {files} more" to "и ещё {files}",
        "{size} will be deleted from the phone for good." to "{size} будет удалено с телефона навсегда.",
        "Deleted: {files}" to "Удалено: {files}",
        "Could not delete: {files}" to "Не удалось удалить: {files}",
        "Already installed" to "Уже установлено",
        "Could not open the file" to "Не удалось открыть файл",
        "No app to open this file" to "Нет приложения, чтобы открыть этот файл",

        // Apps (data/Apps.kt AppSort)
        "By name" to "По имени",
        "By size" to "По размеру",
        "By cache" to "По кешу",
        "Least used" to "По давности",
        "Unused by size" to "Давно не использованные по размеру",
        "Launch" to "Запустить",
        "Search apps…" to "Поиск приложений…",
        "Nothing found" to "Ничего не найдено",
        "Could not open the app" to "Не удалось открыть приложение",
        "No third-party apps" to "Сторонних приложений нет",
        "Size {size} · cache {cache}" to "Размер {size} · кеш {cache}",
        "Last opened: {date}" to "Последний запуск: {date}",
        "no data" to "нет данных",
        "Not opened for more than {days}" to "Не запускалось больше {days}",
        "App" to "Приложение",
        "The app is uninstalled" to "Приложение удалено",
        "Size" to "Размер",
        "Cache" to "Кеш",
        "Last opened" to "Последний запуск",
        "Clear cache" to "Очистить кеш",
        "Uninstall" to "Удалить",
        "“Clear cache” opens the system page of the app: there, Storage → Clear cache. Back here, the sizes update by themselves (the system sometimes updates the cache a little later)." to
            "«Очистить кеш» открывает системную страницу приложения: там «Хранилище» → «Очистить кеш». После возврата размеры обновятся сами (система иногда обновляет кеш с небольшой задержкой).",
        "Could not open the uninstall dialog" to "Не удалось открыть удаление",
        "Could not open the app page" to "Не удалось открыть страницу приложения",

        // First start (ui/PermissionsScreen.kt PERMISSION_STEPS)
        "Files" to "Файлы",
        "Usage" to "Использование",
        "Access to all files" to "Доступ ко всем файлам",
        "To find all the files, count the categories and delete the files you pick, the app needs access to all files." to
            "Чтобы найти все файлы, посчитать категории и удалять выбранные файлы, приложению нужен доступ ко всем файлам.",
        "A system screen opens: turn on the switch next to Discat and come back." to
            "Откроется системный экран: включите переключатель у Discat и вернитесь назад.",
        "Usage data access" to "Доступ к данным об использовании",
        "To know the size and cache of apps and when they were last opened." to
            "Чтобы узнать размер и кеш приложений и когда они запускались в последний раз.",
        "A system list opens: find Discat, allow access and come back." to
            "Откроется системный список: найдите Discat, включите доступ и вернитесь назад.",

        // Settings (ui/SettingsScreen.kt SettingsSection)
        "Settings" to "Настройки",
        "Own categories" to "Свои категории",
        "Language" to "Язык",
        "Appearance" to "Внешний вид",
        "About" to "О программе",
        "Version" to "Версия",
        "They show up in the list of categories on the main page. A category by extension gathers the files with those extensions, a category by folder — every file in the folder. A file can be in several categories." to
            "Появляются в общем списке категорий на главной. Категория по расширению собирает файлы с этими расширениями, по папке — все файлы в папке. Файл может входить в несколько категорий.",
        "No own categories" to "Своих категорий нет",
        "By extension" to "По расширению",
        "By folder" to "По папке",
        "This folder can’t be picked: it isn’t on the phone’s storage or card." to "Эту папку выбрать нельзя: она не на памяти телефона или карте.",
        "Category by extension" to "Категория по расширению",
        "Category by folder" to "Категория по папке",
        "Name" to "Название",
        "For example, Disc images" to "Например, Образы дисков",
        "Extensions" to "Расширения",
        "Several extensions — separated by commas." to "Несколько расширений — через запятую.",
        "Enter the category’s name" to "Введите название категории",
        "Enter at least one extension" to "Введите хотя бы одно расширение",
        "Folder" to "Папка",
        "Category name" to "Название категории",

        "Rename the category" to "Переименовать категорию",
        "Save" to "Сохранить",
        "Exclusions" to "Исключения",
        "Excluded folders" to "Исключённые папки",
        "Files from these folders are not shown on the main page: in installer files, biggest files, duplicates and the trash. The categories still count them." to
            "Файлы из этих папок не показываются на главной: в установочных файлах, самых больших файлах, дубликатах и корзине. В категориях они по-прежнему учитываются.",
        "No excluded folders" to "Исключённых папок нет",
        "Add a folder" to "Добавить папку",

        // Settings → Appearance (Video Player's accent colours, ui/Theme.kt Lk.accents)
        "Accent color" to "Акцентный цвет",
        "Soft pink" to "Нежно-розовый",
        "Lime" to "Лайм",
        "Purple" to "Фиолетовый",
        "Pink" to "Розовый",
        "Orange" to "Оранжевый",
        "Blue" to "Голубой",
        "Red" to "Красный",
        "Teal" to "Бирюзовый",
        "White" to "Белый",
        "Yellow" to "Жёлтый",
        "Cyan" to "Циан",
        "Magenta" to "Пурпурный",
        "Gray" to "Серый",
    )
}
