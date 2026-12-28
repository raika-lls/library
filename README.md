# Книжный уголок

Каталог книг и читательский дневник для Android: поиск в OpenLibrary, чтение, полки, коины и уютный уголок.

## Возможности
- Регистрация и вход; аккаунт хранится только на телефоне, пароль — в виде соли и хеша.
- Поиск по названию, автору и жанру через OpenLibrary API.
- 9 книг с полным текстом, свои книги в PDF, EPUB и TXT, сохранение страницы.
- Полки «Читаю» и «Прочитал», награды, коины, магазин украшений.
- Профиль и отзывы.
- Группа книги; пока чат работает только на одном телефоне.

## Архитектура
MVVM: экран показывает состояние из `AppViewModel`, действие вызывает его функцию, новое состояние приходит через `StateFlow` и сразу сохраняется.

| Слой | Где | Что делает |
| --- | --- | --- |
| UI | `ui/screens`, `MainActivity.kt` | Экраны на Jetpack Compose и навигация |
| ViewModel | `ui/AppViewModel.kt` | Состояние всех экранов в `StateFlow` |
| Сеть | `data/OpenLibrary.kt` | Retrofit, скрыт за интерфейсом `BookSource` |
| Хранение | `data/Storage.kt` | SharedPreferences и JSON, файлы книг |
| Модель | `model/` | Данные и правила, чистый Kotlin |

### Room
`data/db`, `data/RoomStorage.kt` и `data/BookCache.kt` — готовый слой базы данных: 11 таблиц, 2 DAO, перенос старых аккаунтов. Его проверяют `DatabaseTest` и `MappersTest`, но к экранам он пока не подключён: приложение хранит данные через `Storage`.

## Сборка и тесты
JDK 17+, Gradle 8.9. В Android Studio откройте папку с `settings.gradle.kts`.

- `gradle testDebugUnitTest` — unit-тесты, телефон и интернет не нужны.
- `gradle connectedDebugAndroidTest` — база данных, режим полёта и `FlowTest` на эмуляторе.

APK из ветки `main`: [Releases](https://github.com/raika-lls/library/releases/latest). Сборка любого push: **Actions** → **Build APK** → **Artifacts**.

## Что осталось
Подключить Room к экранам и сделать общий чат через Firebase.
