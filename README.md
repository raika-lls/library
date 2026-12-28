# Книжный уголок

Каталог книг и читательский дневник для Android: поиск в OpenLibrary, чтение, полки, коины и уютный уголок.

## Возможности
- Регистрация и вход; аккаунт хранится только на телефоне, пароль — в виде соли и хеша.
- Поиск по названию, автору и жанру через OpenLibrary API.
- 9 книг с полным текстом, свои книги в PDF, EPUB и TXT, сохранение страницы.
- Полки «Читаю» и «Прочитал», награды, коины, магазин украшений.
- Ежедневное напоминание о чтении в 20:00 (экран «Полки»).
- Поиск без интернета: показываются сохранённые результаты.
- Профиль, отзывы, светлая и тёмная тема.
- Группа книги; пока чат работает только на одном телефоне.

## Архитектура
MVVM + Repository. Экран читает личные данные только из Room, действие меняет Room, а новое значение приходит через `Flow`.

| Слой | Где | Что делает |
| --- | --- | --- |
| UI | `ui/screens`, `MainActivity.kt` | Экраны на Jetpack Compose и навигация |
| ViewModel | `ui/*ViewModel.kt` | `Auth`, `Search`, `Library`, `Chat`, `Reminder`: состояние в `StateFlow` |
| Репозитории | `data/UserRepository.kt`, `data/BookRepository.kt` | Единственный источник данных для всех ViewModel |
| База данных | `data/db`, `data/RoomStorage.kt`, `data/BookCache.kt` | Room: 11 таблиц, аккаунты, полки, кэш поиска |
| Сеть | `data/OpenLibrary.kt`, `data/SafeApiCall.kt` | Retrofit; все ошибки сети превращаются в `NetworkError` |
| Фоновая работа | `reminder/`, `data/CacheCleanupWorker.kt` | WorkManager: напоминание и очистка кэша старше 7 дней |
| Модель | `model/` | Данные и правила, чистый Kotlin |

`AppContainer` создаёт общие объекты один раз, `ViewModelFactory` передаёт их в ViewModel.

## Сборка и тесты
JDK 17+, Gradle 8.9. В Android Studio откройте папку с `settings.gradle.kts`.

- `gradle testDebugUnitTest` — unit-тесты, телефон и интернет не нужны.
- `gradle connectedDebugAndroidTest` — база данных, фоновая очистка, режим полёта и `FlowTest` на эмуляторе.

APK из ветки `main`: [Releases](https://github.com/raika-lls/library/releases/latest). Сборка любого push: **Actions** → **Build APK** → **Artifacts**.

## Что осталось
Общий чат через Firebase: сейчас группа книги работает на одном телефоне.
