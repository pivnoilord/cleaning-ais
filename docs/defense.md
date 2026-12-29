# Шпаргалка для защиты (Этап 1)

Короткий сценарий, что показать и где это видно в реализации.

## 1. Демо двух ролей (manager / cleaner)

**Подготовка:** в окружении заданы `APP_DEMO_SEED=true` и пароли `APP_MANAGER_PASSWORD`, `APP_CLEANER_PASSWORD` (значения не показывать публично). Запуск: `.\mvnw.cmd spring-boot:run` при настроенном PostgreSQL.

**Сценарий:**
1. Открыть `http://localhost:8080/login`.
2. Войти как `manager` → открыть `/manager` (кабинет руководителя). Видны валюты и управление курсами (история, установка курса).
3. Выйти (POST logout). Войти как `cleaner` → открыть `/cleaner` (кабинет клинера). Видны валюты/курсы, но действий по изменению нет.
4. Можно показать `GET /api/me` после входа: возвращает `{id, login, fullName, role}` текущего пользователя.

**Где в коде:** `DemoSeedRunner` создаёт `manager` (MANAGER) и `cleaner` (CLEANER, со ставкой) с BCrypt, если их ещё нет. `AuthController#/api/me` отдаёт текущего пользователя.

## 2. Где видно 401 (не аутентифицирован / неверные данные)

- **Гость запрашивает защищённый API:** `GET /api/me` без сессии → `401` JSON `{"error":"Требуется аутентификация"}`.
- **Неверный пароль/логин:** `POST /api/auth/login` (form `username`/`password`) с неправильными данными → `401` JSON `{"error":"Неверный логин или пароль"}`.
- **Неактивный пользователь:** у пользователя `active=false` → Spring Security считает учётку disabled (`UserDetails.isEnabled()`), вход не проходит (аутентификация отклоняется). В БД поле `users.active` по умолчанию `TRUE`; демо-сид создаёт активных.

**Где в коде:** `SecurityConfig.authenticationEntryPoint()` (401 для `/api/**`, для страниц — redirect на `/login`), `SecurityConfig.authenticationFailureHandler()` (401), `DatabaseUserDetailsService.AppUserDetails.isEnabled()`.

## 3. Где видно 403 (нет прав / нет CSRF)

- **Чужой кабинет (роль не подходит):** `cleaner` открывает `/manager` (или `/manager.html`) → `403` (страница «Доступ запрещён»). Аналогично `manager` на `/cleaner` — `403`.
- **Клинер пытается изменить курс:** `POST /api/currencies/USD/rates` под ролью `CLEANER` → `403`.
- **Клинер пытается смотреть историю:** `GET /api/currencies/USD/history` под ролью `CLEANER` → `403`.
- **POST без CSRF:** любой state-changing POST к защищённому `/api/**` (например, logout или установка курса) без заголовка `X-XSRF-TOKEN`/cookie → `403`.

**Где в коде:** `SecurityConfig` — правила `hasRole("MANAGER")` для `/manager`, `/api/currencies/*/history`, `POST /api/currencies/*/rates`; `hasRole("CLEANER")` для `/cleaner`. `accessDeniedHandler()` отдаёт JSON 403 для API и HTML 403 для страниц.

## 4. Как работает CSRF

- Сервер использует `CookieCsrfTokenRepository.withHttpOnlyFalse()`.
- Cookie: `XSRF-TOKEN` (читается JS). Заголовок запроса: `X-XSRF-TOKEN`.
- Фильтр `CsrfCookieFilter` (после `CsrfFilter`) принудительно «материализует» токен, чтобы cookie точно выставилась.
- Эндпоинт `GET /api/auth/csrf` возвращает `204 No Content` (no-store) и гарантирует выдачу/обновление cookie токена.
- Для POST (`/api/auth/login`, `/api/auth/logout`, `/api/currencies/{code}/rates`) клиент должен отправить заголовок `X-XSRF-TOKEN` со значением из cookie `XSRF-TOKEN`.

**Что показать:** в DevTools → Application/Cookies видно `XSRF-TOKEN`; в Network у POST-запроса виден заголовок `X-XSRF-TOKEN`; запрос без него получает `403`.

## 5. Как работает версия курса

- Базовая валюта **KZT** фиксирована: `is_base=true`, текущий курс = `1`, `rateSet=true`, `effectiveAt=null`. Изменить KZT нельзя (`POST /api/currencies/KZT/rates` → `400 "Базовая валюта KZT фиксирована и не изменяется"`).
- Курс хранится как запись в `currency_rates`: `currency_code`, `kzt_per_unit` (KZT за 1 единицу), `effective_at` (UTC), `changed_by` (кто установил).
- **Версионирование:** установка курса не обновляет старую запись, а создаёт новую (`save` новой `CurrencyRate`). Текущий курс = последняя запись по `effective_at DESC, id DESC`.
- **История:** `GET /api/currencies/{code}/history` (MANAGER) возвращает список записей от новых к старым.
- **Ручной ввод:** `POST /api/currencies/{code}/rates` принимает `kztPerUnit` (JSON или form), значение должно быть > 0; иначе `400`.
- **Время:** `effectiveAt = LocalDateTime.now(ZoneOffset.UTC)` (выставляет сервер).

**Что показать:** задать курс USD дважды разными значениями → в истории две записи, в списке валют отображается последний; у KZT изменение отклоняется.
