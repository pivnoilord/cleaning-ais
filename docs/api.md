# API и страницы (Этап 1)

Базовый URL (локально): `http://localhost:8080`.

## Общие правила

- Аутентификация: form-login через Spring Security, сессия cookie `JSESSIONID` (создаётся при необходимости, `SessionCreationPolicy.IF_REQUIRED`).
- Формат JSON-ошибок (для API): `{ "error": "<сообщение>" }`.
- Для защищённых API-запросов без аутентификации возвращается `401` JSON (`{"error":"Требуется аутентификация"}`).
- Для API-запросов без прав/с ошибкой доступа возвращается `403` JSON (`{"error":"Доступ запрещён"}`) (в т.ч. при отсутствии/неверном CSRF для защищённого запроса к `/api/**`).
- Для HTML-страниц: гость перенаправляется на `/login` (`302`), при запрете доступа к странице — `403` HTML («Доступ запрещён»).
- Валидация тела запроса (`@Valid`) при ошибке даёт `400` с сообщением из валидации; бизнес-ошибки — `400`/`404` с `"error"`.

## CSRF

Используется `CookieCsrfTokenRepository.withHttpOnlyFalse()`:

- Cookie: `XSRF-TOKEN` (доступна JS, не HttpOnly).
- Заголовок для небезопасных запросов: `X-XSRF-TOKEN`.
- Значение токена нужно брать из cookie `XSRF-TOKEN` и отправлять в заголовке `X-XSRF-TOKEN` для state-changing запросов (POST/PUT/DELETE и т.п.), включая logout и установку курса.

Как получить/обновить токен:

- `GET /api/auth/csrf` — принудительно выдаёт/обновляет cookie `XSRF-TOKEN` (ответ `204 No Content`, `Cache-Control: no-store`). Токен также выставляется фильтром при обработке запросов.

## Эндпоинты аутентификации

### `GET /api/auth/csrf`

- **Доступ:** публичный.
- **Запрос:** без тела.
- **Ответ:**
  - `204 No Content` — токен сгенерирован/обновлён, cookie `XSRF-TOKEN` установлена. Заголовок `Cache-Control: no-store`.
- **Примечания:** безопасный способ заранее получить CSRF-cookie перед логином/POST-запросами из SPA.

### `POST /api/auth/login`

- **Доступ:** публичный (endpoint обработки формы логина).
- **Запрос:** `application/x-www-form-urlencoded` (или form-data) с полями:
  - `username` — логин;
  - `password` — пароль.
- **Ответы:**
  - `204 No Content` — успешная аутентификация (сессия создана, `Cache-Control: no-store`).
  - `401 Unauthorized` — неверный логин/пароль, тело: `{"error":"Неверный логин или пароль"}`.
- **Примечания:** это не JSON-логин, а form-login Spring Security (`loginProcessingUrl=/api/auth/login`). Для POST требуется корректный CSRF (cookie `XSRF-TOKEN` + заголовок `X-XSRF-TOKEN`).

### `POST /api/auth/logout`

- **Доступ:** аутентифицированный пользователь (требуется валидная сессия и CSRF).
- **Запрос:** без тела (POST).
- **Ответы:**
  - `204 No Content` — выход выполнен (`Cache-Control: no-store`), сессия инвалидирована, cookie `JSESSIONID` удаляется.
  - `401/403` — если нет аутентификации/CSRF (по общим правилам).
- **Примечания:** logout выполняется POST на `/api/auth/logout`.

### `GET /api/me`

- **Доступ:** для корректного ответа — аутентифицированный пользователь. Неаутентифицированный запрос к `/api/**` получает `401`.
- **Запрос:** без тела.
- **Ответы:**
  - `200 OK` — JSON с текущим пользователем:
    ```json
    {
      "id": 1,
      "login": "manager",
      "fullName": "Руководитель",
      "role": "MANAGER"
    }
    ```
  - `401 Unauthorized` — не аутентифицирован (в т.ч. гость): `{"error":"Требуется аутентификация"}`.
- **Примечания:** поле `role` — строка enum (`MANAGER`/`CLEANER`). Ответ с `Cache-Control: no-store`.

## Эндпоинты валют

### `GET /api/currencies`

- **Доступ:** любой аутентифицированный пользователь (`MANAGER` или `CLEANER`).
- **Запрос:** без тела.
- **Ответ:**
  - `200 OK` — массив валют, отсортированный в порядке: `KZT, RUB, USD, EUR, CNY` (прочие — в конце). Пример элемента:
    ```json
    {
      "code": "USD",
      "symbol": "$",
      "name": "Доллар",
      "base": false,
      "currentKztPerUnit": 450.00000000,
      "rateSet": true,
      "effectiveAt": "2026-04-20T10:15:30"
    }
    ```
- **Примечания по полям:**
  - `base` — базовая ли валюта.
  - `currentKztPerUnit` — текущий курс (сколько KZT за 1 единицу). Для KZT всегда `1`.
  - `rateSet` — задан ли курс. Для KZT всегда `true`; для небазовой валюты без истории — `false` и `currentKztPerUnit=null`.
  - `effectiveAt` — время вступления текущего курса (UTC, ISO-формат LocalDateTime) или `null` (для KZT / если курс не задан).

### `GET /api/currencies/{code}/history`

- **Доступ:** только `MANAGER`.
- **Параметры пути:** `code` — код валюты (регистр/пробелы нормализуются в сервисе).
- **Запрос:** без тела.
- **Ответы:**
  - `200 OK` — массив записей истории курса (от новых к старым, `effectiveAt DESC, id DESC`):
    ```json
    {
      "id": 10,
      "currencyCode": "USD",
      "kztPerUnit": 450.00000000,
      "effectiveAt": "2026-04-20T10:15:30",
      "changedByLogin": "manager"
    }
    ```
  - `400 Bad Request` — некорректный код (`{"error":"Код валюты обязателен"}`), если код пустой/`null`.
  - `403 Forbidden` — если роль не `MANAGER`.
  - `404 Not Found` — валюта не найдена (`{"error":"Валюта не найдена: XXX"}`).

### `POST /api/currencies/{code}/rates`

- **Доступ:** только `MANAGER`.
- **Параметры пути:** `code` — код валюты (не `KZT`).
- **Тело запроса (поддерживаются два варианта):**
  1. `Content-Type: application/json`
     ```json
     { "kztPerUnit": 450.50 }
     ```
  2. `Content-Type: application/x-www-form-urlencoded`
     ```
     kztPerUnit=450.50
     ```
- **Ответы:**
  - `200 OK` — курс сохранён, возвращается созданная запись (как элемент истории):
    ```json
    {
      "id": 11,
      "currencyCode": "USD",
      "kztPerUnit": 450.50000000,
      "effectiveAt": "2026-04-20T10:20:00",
      "changedByLogin": "manager"
    }
    ```
  - `400 Bad Request` — ошибки валидации/бизнес-правил, например:
    - `{"error":"Курс обязателен"}` (не передан/`null`);
    - `{"error":"Курс должен быть больше нуля"}` (<= 0);
    - `{"error":"Базовая валюта KZT фиксирована и не изменяется"}` (попытка изменить KZT);
    - `{"error":"Код валюты обязателен"}`;
    - `{"error":"Некорректное тело запроса"}` (нечитаемый JSON).
  - `403 Forbidden` — роль не `MANAGER` или отсутствует/неверный CSRF.
  - `404 Not Found` — валюта или пользователь-автор не найден.
  - `415 Unsupported Media Type` — отсутствует/неподдерживаемый `Content-Type` (ожидается `application/json` или `application/x-www-form-urlencoded`), тело: `{"error":"Неподдерживаемый тип содержимого запроса"}`.
- **Примечания:** изменение курса создаёт новую запись в `currency_rates` (история версионируется), старые записи не перезаписываются. `effective_at` выставляется сервером в UTC.

## Страницы (UI)

| Путь | Доступ | Поведение |
|---|---|---|
| `/` | публичный | `302` redirect на `/login` (`Cache-Control: no-store`). |
| `/login` | публичный | `302` redirect на `/login.html` (`Cache-Control: no-store`). |
| `/manager` | только `MANAGER` | `302` redirect на `/manager.html` (`Cache-Control: no-store`). |
| `/cleaner` | только `CLEANER` | `302` redirect на `/cleaner.html` (`Cache-Control: no-store`). |

Статические ресурсы `/login.html`, `/css/**`, `/js/**`, `/favicon.ico`, `/error` доступны публично. Прямой доступ к `/manager.html`/`cleaner.html` также ограничен ролью (по конфигурации Security).

## Коды состояния (сводка)

- `200 OK` — успешный GET/POST с телом.
- `204 No Content` — успешный login/logout/получение CSRF.
- `302 Found` — redirect на страницу логина/статическую страницу.
- `400 Bad Request` — невалидные данные или нарушение бизнес-правила.
- `401 Unauthorized` — не аутентифицирован / неверные креды.
- `403 Forbidden` — нет прав роли или CSRF-проверка не пройдена.
- `404 Not Found` — ресурс не найден (например, неизвестный код валюты).
- `415 Unsupported Media Type` — отсутствует/неподдерживаемый `Content-Type` у `POST /api/currencies/{code}/rates` (`{"error":"Неподдерживаемый тип содержимого запроса"}`).
- `500 Internal Server Error` — непредвиденная ошибка API (`{"error":"Внутренняя ошибка сервера"}`).
