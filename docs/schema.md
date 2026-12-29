# Схема БД (Этап 1)

Схема управляется Flyway. Миграции:

- `V1__create_users.sql` — таблица пользователей.
- `V2__create_currencies.sql` — справочник валют и история курсов + начальные данные валют.

Базовая валюта — **KZT (тенге)**. Она фиксирована (базовая) и не изменяется через API; курсы остальных валют версионируются (каждое изменение — новая запись в истории).

## Таблица `users`

Назначение: учётные записи для аутентификации и авторизации (руководитель/клинер).

| Поле | Тип | Ограничения / по умолчанию | Описание |
|---|---|---|---|
| `id` | `BIGINT` (IDENTITY) | `PRIMARY KEY`, генерируется БД (`GENERATED ALWAYS AS IDENTITY`) | Идентификатор пользователя. |
| `login` | `VARCHAR(64)` | `NOT NULL`, `UNIQUE` | Логин для входа. |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | Хеш пароля (BCrypt). |
| `full_name` | `VARCHAR(150)` | `NOT NULL` | ФИО/отображаемое имя. |
| `role` | `VARCHAR(16)` | `NOT NULL`, `CHECK (role IN ('MANAGER','CLEANER'))` | Роль: `MANAGER` или `CLEANER`. |
| `hourly_rate` | `NUMERIC(12,2)` | `NULL`, `CHECK (hourly_rate IS NULL OR hourly_rate >= 0)` | Почасовая ставка. |
| `active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Активен ли пользователь (неактивный не может войти). |

Дополнительное ограничение целостности:

- `ck_users_cleaner_hourly_rate`: для `CLEANER` ставка обязательна (`hourly_rate IS NOT NULL`), для `MANAGER` — должна отсутствовать (`hourly_rate IS NULL`).

Связи: на `users(id)` ссылается `currency_rates.changed_by`.

## Таблица `currencies`

Назначение: справочник валют системы.

| Поле | Тип | Ограничения / по умолчанию | Описание |
|---|---|---|---|
| `code` | `VARCHAR(3)` | `PRIMARY KEY` | Код валюты (ISO-подобный, напр. `KZT`, `USD`). |
| `symbol` | `VARCHAR(8)` | `NOT NULL` | Символ валюты. |
| `name` | `VARCHAR(32)` | `NOT NULL` | Название валюты. |
| `is_base` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Признак базовой валюты. |

Начальные данные (V2):

| code | symbol | name | is_base |
|---|---|---|---|
| KZT | ₸ | Тенге | TRUE |
| RUB | ₽ | Рубль | FALSE |
| USD | $ | Доллар | FALSE |
| EUR | € | Евро | FALSE |
| CNY | ¥ | Юань | FALSE |

Примечание: KZT — базовая валюта, её курс фиксирован как 1 и не подлежит изменению.

## Таблица `currency_rates`

Назначение: версионированная история курсов валют к тенге («сколько KZT за 1 единицу валюты»).

| Поле | Тип | Ограничения / по умолчанию | Описание |
|---|---|---|---|
| `id` | `BIGINT` (IDENTITY) | `PRIMARY KEY`, генерируется БД | Идентификатор записи курса. |
| `currency_code` | `VARCHAR(3)` | `NOT NULL`, `REFERENCES currencies(code)` | Валюта, к которой относится курс. |
| `kzt_per_unit` | `NUMERIC(20,8)` | `NOT NULL`, `CHECK (kzt_per_unit > 0)` | Курс: сколько KZT за 1 единицу валюты (строго > 0). |
| `effective_at` | `TIMESTAMP` | `NOT NULL` | Момент вступления курса в силу (UTC, выставляется приложением). |
| `changed_by` | `BIGINT` | `NOT NULL`, `REFERENCES users(id)` | Пользователь (руководитель), установивший курс. |

Индекс:

- `idx_currency_rates_code_effective_at` на `(currency_code, effective_at DESC)` — для быстрого получения актуального/исторического курса по валюте.

Связи:

- `currency_rates.currency_code` → `currencies.code` (многие курсы к одной валюте).
- `currency_rates.changed_by` → `users.id` (многие курсы, установленные пользователем).

## Семантика курсов (как реализовано)

- Текущий курс валюты — последняя запись по `effective_at DESC, id DESC`.
- Установка курса **не перезаписывает** старые записи, а добавляет новую (версионирование/история).
- Для базовой валюты `KZT` курс считается фиксированным (`1`, `rateSet=true`, дата вступления не задаётся) и менять его через API нельзя.
- Для небазовой валюты без записей в истории `currentKztPerUnit = null`, `rateSet = false`.
- Время `effective_at` сохраняется как `LocalDateTime.now(ZoneOffset.UTC)` (UTC).
