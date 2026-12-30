# STATUS — cleaning-ais (этапы 1–9)

## Итог этапов 4–9

Локальная сборка JDK 21 прошла, 21 тест, включая CatalogApiTests.teamWorkflow. Независимый статический обзор интеграции и прав APPROVED. После обзора добавлены запрет параллельных интервалов одного клинера и проверка доработки после последнего возврата.

| Этап | Реализация | Проверка |
|---|---|---|
| 4 · 2567b3f | ShiftController.clock, V5 work_logs, start/stop | Два клинера, отказ постороннему, повторный старт |
| 5 · 4231983 | V6 site_tasks, shift_tasks, shift_photos, task/photo/submit | Снимок шаблона, блокировка сдачи, PNG через HTTP |
| 6 · 9886b1e | V7 shift_reviews, return/approve | Доработка, повторная приёмка без дубля |
| 7 · 8e59757 | V8 materials, worker_rates, material_usage | Новый курс не меняет списание, нулевой расход отклонён |
| 8 · 6b1a166 | ShiftController.report, GET /api/manager/report | 1800 − 1000 − 200 = 600 ₸, 50 % |
| 9 | operations.js, печать, docs/demo.sql, README и docs | Чистая PostgreSQL 17.12, демосценарий, обе роли |

Проверки накопительные. На отдельной PostgreSQL проверены миграции, вход руководителя и клинера, отчёт, начало, задача, фото, завершение и отправка. Сервисы остановлены. Печать в браузере, удалённый CI и публикация не подтверждены. Полный перечень маршрутов в docs/api.md. Ниже исторические записи.

## Статус
- Этап 1 принят ранее.
- Этап 2 реализован и принят. Этап 3 реализован и принят после полного `verify`.

## Что готово на этапе 1
- Проект `C:\workai\office\projects\cleaning-ais` (git init, локальный git user `pivnoilord`); `.gitignore`, `.env.example` (без секретов), Maven Wrapper (`only-script`), `pom.xml`, CI workflow.
- Flyway V1 (`users`) и V2 (`currencies`, `currency_rates`, 5 валют).
- Spring Security: форма входа, CSRF cookie `XSRF-TOKEN` (JS-readable) + заголовок `X-XSRF-TOKEN`, JSON 401/403 для `/api/**`, редирект гостя на `/login`, 403 для чужой роли; auth API `/api/auth/csrf`, `/api/auth/login`, `/api/auth/logout`, `/api/me`.
- Кабинеты `/manager` и `/cleaner`; переключатель валют (только отображение); форма и история курсов для руководителя.
- Демо-сид `manager`/`cleaner` (BCrypt, пароли из env, без дублей/сброса).
- Документация: `README.md`, `docs/api.md`, `docs/schema.md`, `docs/defense.md`.
- Тесты (H2, PostgreSQL mode): 15 тестов, 0 падений/ошибок.
- Исправлено по итогам живого прогона:
  - `ApiExceptionHandler`: отсутствующий/неподдерживаемый `Content-Type` на `POST /api/currencies/{code}/rates` → `415` JSON; нечитаемый JSON → `400` JSON (было `500`). Добавлен тест.
  - `CurrencyService.setRate`: `effectiveAt` обрезается до микросекунд (совпадает с PostgreSQL `TIMESTAMP` и последующими GET). Добавлены проверки в тест.
- Финальный verify (JDK 21, после правок): `BUILD SUCCESS`, Tests run: 15, Failures: 0, Errors: 0, Skipped: 0.

## Живой прогон (PostgreSQL 17.12, JDK 21, факты)
- Запуск: собранный JAR, `SPRING_PROFILES_ACTIVE=local`, `APP_DEMO_SEED=true`, одноразовые пароли демо-пользователей только в env процесса (в отчёт не выводились).
- Старт приложения подтверждён; профиль `local`; в логе нет `ERROR`.
- Flyway: V1 и V2 — `success`; таблицы `users`, `currencies`, `currency_rates`, `flyway_schema_history` созданы.
- Гость: `/`, `/manager`, `/cleaner`, `/manager.html`, `/cleaner.html` → 302 на `/login` (`Cache-Control: no-store`); `/api/me`, `/api/currencies` → 401 JSON (`Требуется аутентификация`, no-store); `/login.html` → 200.
- `GET /api/auth/csrf` (свежая сессия): 204, no-store, `Set-Cookie: XSRF-TOKEN=...` без `HttpOnly`.
- Вход без CSRF → 403 JSON (`Доступ запрещён`); неверный пароль с CSRF → 401 JSON (`Неверный логин или пароль`); сессия не создаётся.
- Вход `manager` и `cleaner`: 204, no-store; `/api/me` возвращает `login`/`role` без хешей и паролей.
- Роли: `manager` → `/manager` редирект на `/manager.html`, `/cleaner*` → 403 HTML; `cleaner` → `/cleaner` → `/cleaner.html`, `/api/currencies` → 200 (видит курс USD 455.25), `/manager*` → 403 HTML, `/api/currencies/USD/history` → 403 JSON, `POST /api/currencies/EUR/rates` → 403 JSON.
- Валюты: 5 записей в порядке `KZT,RUB,USD,EUR,CNY`; `KZT` — `base=true`, `currentKztPerUnit=1`, `effectiveAt=null`; остальные до установки курса — `rateSet=false`, значения `null`.
- Курсы: `POST /api/currencies/USD/rates` без CSRF → 403; JSON `{"kztPerUnit":450.50}` → 200; form `kztPerUnit=455.25` → 200; id возрастают, `changedByLogin=manager`; `effectiveAt` из POST совпадает с `GET /api/currencies` и `/history`; история от новых к старым; текущий USD = 455.25.
- Валидация: `KZT` → 400; `0` → 400; пустая форма → 400; без `Content-Type` → 415 JSON; битый JSON → 400 JSON; неизвестный код → 404 JSON; лишние записи не созданы.
- Logout: без CSRF → 403 (сессия жива), с CSRF → 204; после logout `/api/me` → 401.
- В БД: 2 активных пользователя (`manager`/`MANAGER`, `cleaner`/`CLEANER`), пароли — BCrypt (60 символов); 5 валют; 2 курса USD с автором `manager`.
- Утечки: пароли и BCrypt-хеши не встречаются в HTTP-ответах.
- Очистка: процесс остановлен (`taskkill /PID ... /T /F`), PID отсутствует, порт 8080 закрыт; тестовые пользователи и курсы удалены (`users|rates|currencies|flyway = 0|0|5|2`), схема и Flyway сохранены.

## Что дальше
- Один commit `feat: вход, стартовые кабинеты и валютные настройки`; `gh repo create cleaning-ais --public --source=. --remote=origin --push`.
- Этапы 2+ — по отдельному ТЗ.

## Вердикт QA
- До живого прогона (qa-reviewer, свежий контекст): `FIX` — 1 BLOCKER (живой запуск на PostgreSQL 17 не подтверждён), 4 NIT (2 исправлены: мёртвый метод в тесте, неиспользуемый import; остались 2 минорных: нет отдельного MockMvc-теста на redirect гостя со страниц на `/login`, мелкая обработка non-API exception).
- Повторная приёмка (qa-reviewer, свежий контекст): **APPROVED**, 0 BLOCKER. Живой прогон на PostgreSQL 17 и оба исправления подтверждены по коду, тестам и санитизированному отчёту; verify 15/0/0/0.
- NIT (не блокируют, на будущее): (1) `kztPerUnit=abc` в form → 500 вместо 400 (`MethodArgumentTypeMismatchException`); (2) общий `Exception`-handler маскирует часть штатных web-ошибок; (3) нет MockMvc-теста на redirect гостя со страниц; (4) неиспользуемые импорты в `CurrencyRateRepository`; (5) гигиена логов/`target` в рабочей копии.

## Этап 2 — сделано
- Flyway V3 для клиентов, договоров и объектов уборки.
- API руководителя для CRUD клиентов, договоров и объектов.
- Проверки уникальности номера договора, принадлежности валюты и периода действия.
- Расчёт эквивалента цены выхода в KZT по текущему курсу, включая корректный ответ при незаданном курсе и базовую валюту KZT.
- Вкладки «Клиенты», «Договоры» и «Объекты» в кабинете руководителя, включая карточку объекта.
- Документация API, схемы и защиты обновлена под этап 2.
- `CatalogApiTests`: 5 тестов, 0 падений/ошибок.
- Полный набор тестов: 20 тестов, 0 падений/ошибок.
- `mvn -B -DskipTests package`: `BUILD SUCCESS`.

## Вердикт QA этапа 2
- **APPROVED**, 0 BLOCKER.
- Проверены CRUD клиентов, договоров и объектов, уникальность номера договора, ссылки на существующие сущности, период договора, ограничения размеров и положительности чисел, расчёт KZT по текущему курсу и поведение при отсутствии курса.
- Проверены гость (`401` JSON), роль `CLEANER` (`403` JSON), роль `MANAGER`, CSRF на изменяющих запросах и миграция V3.
- Этапы 3–9 не запускались.

## Этап 3 — сделано
- Добавлены миграции V4 для `shifts` и `shift_workers`.
- Руководитель создаёт смену на объекте с периодом, снимком цены выхода в KZT и одним или несколькими клинерами.
- При назначении сохраняется снимок почасовой ставки. Уникальное ограничение исключает повторное назначение.
- `GET /api/manager/shifts` поддерживает календарный фильтр по периоду, `GET /api/cleaner/shifts` возвращает только назначения текущего клинера.
- Обновлены `README.md`, `docs/api.md`, `docs/schema.md`.
- Полный `verify`: `Tests run: 20, Failures: 0, Errors: 0`, `BUILD SUCCESS`.
- В мобильный кабинет клинера добавлен блок «Моё расписание» через `GET /api/cleaner/shifts`.


## Вердикт QA этапа 3
- **APPROVED**, 0 BLOCKER.
- Изначально проверены миграции V1–V4 и загрузка контекста. Назначения, снимки и приватность расписания проверены позднее в teamWorkflow.
