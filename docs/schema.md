# Схема БД (Этапы 1–2)

Схема управляется Flyway. Миграции:

- `V1__create_users.sql` — таблица пользователей.
- `V2__create_currencies.sql` — справочник валют и история курсов + начальные данные валют.
- `V3__create_clients_contracts_objects.sql` — клиенты, договоры и объекты уборки (связь клиент → договор → объект).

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

## Миграция V3: клиенты, договоры, объекты

Связь: **клиент → договор → объект уборки**. Один клиент может иметь несколько договоров; один договор — несколько объектов. Валюта объекта всегда определяется валютой его договора (в API цена объекта задаётся без валюты).

### Таблица `clients`

Назначение: справочник клиентов компании.

| Поле | Тип | Ограничения / по умолчанию | Описание |
|---|---|---|---|
| `id` | `BIGINT` (IDENTITY) | `PRIMARY KEY`, генерируется БД (`GENERATED ALWAYS AS IDENTITY`) | Идентификатор клиента. |
| `name` | `VARCHAR(200)` | `NOT NULL` | Название/имя клиента. |
| `phone` | `VARCHAR(32)` | `NULL` | Телефон (необязательно). |
| `email` | `VARCHAR(120)` | `NULL` | Email (необязательно). |

Ограничения:

- `ck_clients_name_not_blank`: `CHECK (length(trim(name)) > 0)` — имя не может быть пустым/из одних пробелов.

### Таблица `contracts`

Назначение: договоры с клиентами. Валюта договора используется для цен выхода всех его объектов.

| Поле | Тип | Ограничения / по умолчанию | Описание |
|---|---|---|---|
| `id` | `BIGINT` (IDENTITY) | `PRIMARY KEY`, генерируется БД | Идентификатор договора. |
| `client_id` | `BIGINT` | `NOT NULL`, `REFERENCES clients(id)` | Клиент-владелец договора. |
| `number` | `VARCHAR(64)` | `NOT NULL`, `UNIQUE` (`uq_contracts_number`) | Уникальный номер договора. |
| `currency_code` | `VARCHAR(3)` | `NOT NULL`, `REFERENCES currencies(code)` | Валюта договора (из справочника `currencies`). |
| `starts_on` | `DATE` | `NOT NULL` | Дата начала действия договора. |
| `ends_on` | `DATE` | `NOT NULL` | Дата окончания действия договора. |

Ограничения:

- `uq_contracts_number`: `UNIQUE (number)` — номер договора уникален (в приложении дубль отклоняется `400`).
- `ck_contracts_number_not_blank`: `CHECK (length(trim(number)) > 0)` — номер не может быть пустым.
- `ck_contracts_period`: `CHECK (ends_on >= starts_on)` — дата окончания не раньше даты начала.

Индекс:

- `idx_contracts_client` на `(client_id)` — выборка договоров клиента.

### Таблица `cleaning_objects`

Назначение: объекты уборки, закреплённые за договором.

| Поле | Тип | Ограничения / по умолчанию | Описание |
|---|---|---|---|
| `id` | `BIGINT` (IDENTITY) | `PRIMARY KEY`, генерируется БД | Идентификатор объекта. |
| `contract_id` | `BIGINT` | `NOT NULL`, `REFERENCES contracts(id)` | Договор, к которому относится объект. |
| `name` | `VARCHAR(200)` | `NOT NULL` | Название объекта. |
| `address` | `VARCHAR(300)` | `NOT NULL` | Адрес объекта. |
| `area_sqm` | `NUMERIC(10,2)` | `NULL` | Площадь, м² (необязательно, строго > 0). |
| `exit_price` | `NUMERIC(14,2)` | `NOT NULL` | Цена выхода в валюте договора (строго > 0). |

Ограничения:

- `ck_cleaning_objects_area_positive`: `CHECK (area_sqm IS NULL OR area_sqm > 0)`.
- `ck_cleaning_objects_exit_price_positive`: `CHECK (exit_price > 0)`.
- `ck_cleaning_objects_name_not_blank`: `CHECK (length(trim(name)) > 0)`.
- `ck_cleaning_objects_address_not_blank`: `CHECK (length(trim(address)) > 0)`.

Индекс:

- `idx_cleaning_objects_contract` на `(contract_id)` — выборка объектов договора и подсчёт их количества.

### Связи V3

- `contracts.client_id` → `clients.id` (многие договоры к одному клиенту).
- `contracts.currency_code` → `currencies.code` (многие договоры в одной валюте).
- `cleaning_objects.contract_id` → `contracts.id` (многие объекты к одному договору).

### Семантика цены выхода и эквивалента в KZT

- **Цена выхода (`exit_price`)** хранится в валюте договора (`contracts.currency_code`). В API цена объекта принимается без валюты; нормализуется к 2 знакам после запятой (`NUMERIC(14,2)`), должна быть строго больше нуля.
- **Курс** берётся из `currency_rates` для валюты договора: последняя запись по `effective_at DESC, id DESC`. Для базовой валюты `KZT` курс фиксирован: `rateSet = true`, `kztPerUnit = 1`, `rateEffectiveAt = null`.
- **Эквивалент в KZT**: `exit_price * kztPerUnit`, округление до 2 знаков (`RoundingMode.HALF_UP`).
- **Если курс валюты не задан** (нет записей в `currency_rates` для небазовой валюты): `rateSet = false`, `kztPerUnit = null`, `kztEquivalent = null`, а в поле `rateNote` возвращается честная пометка `Курс <CODE> не задан — эквивалент в KZT недоступен`. При наличии курса `rateNote = null`, а `rateEffectiveAt` содержит дату/время курса (UTC, `LocalDateTime`).
- Валюты не удаляются и не меняются при изменении курса: установка нового курса добавляет запись в историю, и эквиваленты во всех карточках/списках объектов начинают считаться по новому текущему курсу.

## Этап 3

`shifts` хранит объект, период и зафиксированную цену выхода в KZT. `shift_workers` связывает смену с клинером и хранит снимок его почасовой ставки. Уникальное ограничение `(shift_id, worker_id)` исключает повторное назначение.
