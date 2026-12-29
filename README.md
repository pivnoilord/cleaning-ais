# Cleaning AIS — Этап 2

Учебный проект «АИС клининговой компании» (Этап 1: вход, стартовые кабинеты и валютные настройки; Этап 2: клиенты, договоры, объекты уборки и расчёт эквивалента в KZT).

## Стек

- Java 21
- Spring Boot 3.5.16 (Web, Spring Security, Spring Data JPA, Validation)
- PostgreSQL 17 (основная БД)
- Flyway (миграции БД)
- Maven Wrapper (`mvnw` / `mvnw.cmd`)
- H2 (только для тестов, профиль `test`)
- CI: GitHub Actions (`.github/workflows/ci.yml`)

## Возможности этапа 2

- **Клиенты**: справочник клиентов (название, телефон, email), создание и редактирование руководителем.
- **Договоры**: договор привязан к клиенту, имеет уникальный номер, валюту (из справочника валют), период действия; в списке считается количество объектов.
- **Объекты уборки**: объект привязан к договору; хранит название, адрес, площадь (необязательно) и цену выхода в валюте договора.
- **Эквивалент в KZT**: цена выхода пересчитывается по текущему курсу валюты договора. Если курс не задан, API честно возвращает `rateSet=false`, `kztPerUnit=null`, `kztEquivalent=null` и текст `rateNote` («Курс <CODE> не задан — эквивалент в KZT недоступен»). Для базовой валюты KZT `rateSet=true`, `kztPerUnit=1`, эквивалент равен цене.
- **Кабинет руководителя (`/manager`)**: вкладки «Валюты» (без изменений этапа 1), «Клиенты», «Договоры», «Объекты». Для объектов доступны список, создание/редактирование и карточка объекта с клиентом, договором, расчётом курса и эквивалентом в KZT.
- Доступ к `/api/manager/**` — только роль `MANAGER`; `CLEANER` получает `403`, гость — `401` JSON. Все изменяющие запросы защищены CSRF.

## Структура (ключевое)

- `src/main/java/kz/cleaning/ais/` — код приложения (пакет `kz.cleaning.ais`).
  - `auth/` — вход, CSRF, `/api/me`.
  - `user/` — пользователи и роли.
  - `currency/` — валюты, история курсов, `CurrencyService` (`listCurrencies`, `history`, `setRate`, `currentRate`), `CurrentRate`.
  - `catalog/` — клиенты, договоры, объекты: сущности `Client`, `Contract`, `CleaningObject`, репозитории, DTO запросов/ответов, `CatalogService`, `CatalogController` (`/api/manager/...`).
  - `common/` — JSON-обработка ошибок (`ApiExceptionHandler`), исключения.
  - `config/` — Spring Security, CSRF-фильтр, демо-сид, статические страницы.
- `src/main/resources/db/migration/` — Flyway-миграции:
  - `V1__create_users.sql` — пользователи;
  - `V2__create_currencies.sql` — валюты, история курсов, начальные валюты;
  - `V3__create_clients_contracts_objects.sql` — клиенты, договоры, объекты уборки.
- `src/main/resources/static/` — статические страницы (`login.html`, `manager.html`, `cleaner.html`), скрипты (`js/api.js`, `js/manager.js`, `js/catalog.js`, `js/cleaner.js`, `js/login.js`), стили (`css/styles.css`).
- `src/test/` — тесты (JUnit 5, MockMvc, H2 в PostgreSQL-режиме):
  - `CleaningAisApplicationTests` — вход, роли, CSRF, валюты/курсы, валидация;
  - `CatalogApiTests` — клиенты/договоры/объекты, расчёт эквивалента KZT, валидация, доступ, миграция V3;
  - `DemoSeedRunnerTest` — демо-сид.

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

Тесты используют профиль `test` и in-memory H2 (PostgreSQL-совместимый режим), реальные секреты не требуются. Ожидаемый результат: `BUILD SUCCESS`, 20 тестов, 0 падений/ошибок.

## Локальный запуск (с PostgreSQL)

1. Задайте переменные окружения `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (и при необходимости переменные демо-сида).
2. Запустите приложение:

```powershell
.\mvnw.cmd spring-boot:run
```

3. Откройте `http://localhost:8080/login`.

При старте Flyway автоматически применит миграции V1–V3 (включая создание таблиц клиентов, договоров и объектов).

## Роли и кабинеты

- `MANAGER` (руководитель) — кабинет `/manager` (страница `manager.html`): вкладки «Валюты», «Клиенты», «Договоры», «Объекты», управление курсами и справочником клиентов/договоров/объектов.
- `CLEANER` (клинер) — кабинет `/cleaner` (страница `cleaner.html`), просмотр валют/курсов (без изменения). Доступ к `/api/manager/**` у клинера отсутствует (`403`).

Страницы `/manager` и `/cleaner` отдают редирект на соответствующий `*.html` (с `Cache-Control: no-store`). Доступ к кабинетам ограничен ролью; у гостя — редирект на `/login`, у чужой роли — `403`.

## Демо-сид

При `APP_DEMO_SEED=true` при старте создаются демо-пользователи (если их ещё нет):

- `manager` (роль `MANAGER`, ФИО «Руководитель») — пароль из `APP_MANAGER_PASSWORD`.
- `cleaner` (роль `CLEANER`, ФИО «Клинер», почасовая ставка задана) — пароль из `APP_CLEANER_PASSWORD`.

Особенности: пароли хранятся как BCrypt-хеш; если пользователь с логином уже существует — создание пропускается (без дублей и без сброса существующего пароля). Если сид включён, а пароль не задан — приложение падает с понятной ошибкой.

## CI

GitHub Actions (`.github/workflows/ci.yml`): на `push` и `pull_request` выполняется сборка и тесты на Ubuntu с JDK 21 (Temurin) командой `./mvnw -B verify`.
