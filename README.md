# Книжный уголок

Каталог книг и читательский дневник для Android: поиск в OpenLibrary, чтение, полки, коины и уютный уголок.

## Возможности
- Регистрация и вход; аккаунт хранится только на телефоне, пароль — в виде соли и хеша.
- Поиск по названию, автору и жанру через OpenLibrary API.
- 9 книг с полным текстом, свои книги в PDF, EPUB и TXT, сохранение страницы.
- Полки «Читаю» и «Прочитал», награды, коины, магазин украшений.
- Ежедневное напоминание о чтении в 20:00 (экран «Полки»).
- Группа книги; пока чат работает только на одном телефоне.

## Архитектура
MVVM. Зависимости идут в одну сторону: экран → ViewModel → репозиторий → сеть или хранилище.

| Слой | Где | Что делает |
| --- | --- | --- |
| UI | `ui/screens`, `MainActivity.kt` | Экраны на Jetpack Compose и навигация |
| ViewModel | `ui/*ViewModel.kt` | `Auth`, `Search`, `Library`, `Chat`, `Reminder`: состояние в `StateFlow` |
| Репозитории | `data/UserRepository.kt`, `data/BookRepository.kt` | Единственный источник данных для всех ViewModel |
| Источники | `data/OpenLibrary.kt`, `data/Storage.kt` | Retrofit и SharedPreferences за интерфейсами `BookSource` и `AppStorage` |
| Фоновая работа | `reminder/` | `CoroutineWorker` и WorkManager |
| Модель | `model/` | Данные и правила, чистый Kotlin |

`AppContainer` создаёт общие объекты один раз, `ViewModelFactory` передаёт их в ViewModel.

## Сборка и тесты
JDK 17+, Gradle 8.9. В Android Studio откройте папку с `settings.gradle.kts`.

- `gradle testDebugUnitTest` — unit-тесты, телефон и интернет не нужны.
- `gradle connectedDebugAndroidTest` — `FlowTest` проходит всё приложение на эмуляторе.

APK собирается при каждом push: вкладка **Actions** → последний запуск **Build APK** → **Artifacts**.

## Что осталось
Room вместо SharedPreferences и общий чат через Firebase.
