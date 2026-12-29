# Cleaning AIS — Этап 1

Учебный проект «АИС клининговой компании» (Этап 1: вход, стартовые кабинеты и валютные настройки).

## Стек

- Java 21
- Spring Boot 3.5.16 (Web, Spring Security, Spring Data JPA, Validation)
- PostgreSQL 17 (основная БД)
- Flyway (миграции БД)
- Maven Wrapper (`mvnw` / `mvnw.cmd`)
- H2 (только для тестов, профиль `test`)
- CI: GitHub Actions (`.github/workflows/ci.yml`)

## Структура (ключевое)

- `src/main/java/kz/cleaning/ais/` — код приложения (пакет `kz.cleaning.ais`).
- `src/main/resources/db/migration/` — Flyway-миграции `V1__create_users.sql`, `V2__create_currencies.sql`.
- `src/main/resources/static/` — статические страницы (`login.html`, `manager.html`, `cleaner.html`).
- `src/test/` — тесты (JUnit 5, Spring Boot Test, профиль `test`).

## Настройка окружения

1. Установите PostgreSQL 17 и создайте БД (например, `cleaning_ais`).
2. Скопируйте `.env.example` в `.env` (или задайте переменные окружения) и укажите свои значения. **Реальные пароли/секреты в репозиторий не коммитить.**

Переменные (см. `.env.example`):

- `DB_URL` — JDBC URL PostgreSQL (например, `jdbc:postgresql://localhost:5432/cleaning_ais`).
- `DB_USERNAME`, `DB_PASSWORD` — учётные данные БД.
- `APP_DEMO_SEED` — включить создание демо-пользователей при старте (`true`/`false`).
- `APP_MANAGER_PASSWORD`, `APP_CLEANER_PASSWORD` — пароли демо-пользователей (используются только когда `APP_DEMO_SEED=true`).

Приложение читает конфигурацию из переменных окружения (см. `src/main/resources/application.yml`, порт по умолчанию `8080`).

## Запуск тестов

```powershell
.\mvnw.cmd -B verify
```

Тесты используют профиль `test` и in-memory H2 (PostgreSQL-совместимый режим), реальные секреты не требуются.

## Локальный запуск (с PostgreSQL)

1. Задайте переменные окружения `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (и при необходимости переменные демо-сида).
2. Запустите приложение:

```powershell
.\mvnw.cmd spring-boot:run
```

3. Откройте `http://localhost:8080/login`.

При старте Flyway автоматически применит миграции.

## Роли и кабинеты

- `MANAGER` (руководитель) — кабинет `/manager` (страница `manager.html`), доступ к управлению курсами валют.
- `CLEANER` (клинер) — кабинет `/cleaner` (страница `cleaner.html`), просмотр валют/курсов (без изменения).

Страницы `/manager` и `/cleaner` отдают редирект на соответствующий `*.html` (с `Cache-Control: no-store`). Доступ к кабинетам ограничен ролью; у гостя — редирект на `/login`, у чужой роли — `403`.

## Демо-сид

При `APP_DEMO_SEED=true` при старте создаются демо-пользователи (если их ещё нет):

- `manager` (роль `MANAGER`, ФИО «Руководитель») — пароль из `APP_MANAGER_PASSWORD`.
- `cleaner` (роль `CLEANER`, ФИО «Клинер», почасовая ставка задана) — пароль из `APP_CLEANER_PASSWORD`.

Особенности: пароли хранятся как BCrypt-хеш; если пользователь с логином уже существует — создание пропускается (без дублей и без сброса существующего пароля). Если сид включён, а пароль не задан — приложение падает с понятной ошибкой.

## CI

GitHub Actions (`.github/workflows/ci.yml`): на `push` и `pull_request` выполняется сборка и тесты на Ubuntu с JDK 21 (Temurin) командой `./mvnw -B verify`.
