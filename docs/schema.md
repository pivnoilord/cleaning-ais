# Схема БД и связи таблиц

Схемой управляет Flyway. В базе PostgreSQL 17 и в профиле H2 применяются одни и те же SQL-файлы. На диаграмме линия от родителя к дочерней таблице означает внешний ключ. Окружность со стороны родителя допускает отсутствие ссылки.

```mermaid
erDiagram
    users ||--o{ currency_rates : changed_by
    currencies ||--o{ currency_rates : currency_code
    clients ||--o{ contracts : client_id
    currencies ||--o{ contracts : currency_code
    contracts ||--o{ cleaning_objects : contract_id
    cleaning_objects ||--o{ shifts : object_id
    shifts ||--o{ shift_workers : shift_id
    users ||--o{ shift_workers : worker_id
    shift_workers ||--o{ work_logs : shift_worker_id
    cleaning_objects ||--o{ site_tasks : object_id
    shifts ||--o{ shift_tasks : shift_id
    shifts ||--o{ shift_photos : shift_id
    users ||--o{ shift_photos : author
    shifts ||--o{ shift_reviews : shift_id
    users ||--o{ shift_reviews : reviewer
    users ||--o{ worker_rates : worker_id
    currencies ||--o{ worker_rates : currency
    currency_rates |o--o{ worker_rates : rate_id
    currencies ||--o{ materials : currency
    currency_rates |o--o{ materials : rate_id
    materials ||--o{ material_usage : material_id
    shifts ||--o{ material_usage : shift_id
    users ||--o{ material_usage : recorded_by
```

## Миграции каталога и пользователей

- `V1__create_users.sql` — таблица пользователей.
- `V2__create_currencies.sql` — справочник валют и история курсов + начальные данные валют.
- `V3__create_clients_contracts_objects.sql` — клиенты, договоры и объекты уборки (связь клиент → договор → объект).

Базовая валюта — **RUB (рубль)**. Она фиксирована (базовая) и не изменяется через API; курсы остальных валют версионируются (каждое изменение — новая запись в истории).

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
| `code` | `VARCHAR(3)` | `PRIMARY KEY` | Код валюты (ISO-подобный, напр. `RUB`, `USD`). |
| `symbol` | `VARCHAR(8)` | `NOT NULL` | Символ валюты. |
| `name` | `VARCHAR(32)` | `NOT NULL` | Название валюты. |
| `is_base` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Признак базовой валюты. |

Справочник после V9 (`V9__ruble_base.sql`). V1–V8 сохранены для проверки контрольных сумм Flyway. V9 меняет базовую валюту и названия денежных столбцов только после проверки отсутствия прежних сумм.

| code | symbol | name | is_base |
|---|---|---|---|
| RUB | ₽ | Рубль | TRUE |
| USD | $ | Доллар | FALSE |
| EUR | € | Евро | FALSE |
| CNY | ¥ | Юань | FALSE |

Примечание: RUB — базовая валюта, её курс фиксирован как 1 и не подлежит изменению.

## Таблица `currency_rates`

Назначение: версионированная история курсов валют к рублю («сколько RUB за 1 единицу валюты»).

| Поле | Тип | Ограничения / по умолчанию | Описание |
|---|---|---|---|
| `id` | `BIGINT` (IDENTITY) | `PRIMARY KEY`, генерируется БД | Идентификатор записи курса. |
| `currency_code` | `VARCHAR(3)` | `NOT NULL`, `REFERENCES currencies(code)` | Валюта, к которой относится курс. |
| `rub_per_unit` | `NUMERIC(20,8)` | `NOT NULL`, `CHECK (rub_per_unit > 0)` | Курс: сколько RUB за 1 единицу валюты (строго > 0). |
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
- Для базовой валюты `RUB` курс считается фиксированным (`1`, `rateSet=true`, дата вступления не задаётся) и менять его через API нельзя.
- Для небазовой валюты без записей в истории `currentRubPerUnit = null`, `rateSet = false`.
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

### Семантика цены выхода и эквивалента в RUB

- **Цена выхода (`exit_price`)** хранится в валюте договора (`contracts.currency_code`). В API цена объекта принимается без валюты; нормализуется к 2 знакам после запятой (`NUMERIC(14,2)`), должна быть строго больше нуля.
- **Курс** берётся из `currency_rates` для валюты договора: последняя запись по `effective_at DESC, id DESC`. Для базовой валюты `RUB` курс фиксирован: `rateSet = true`, `rubPerUnit = 1`, `rateEffectiveAt = null`.
- **Эквивалент в RUB**: `exit_price * rubPerUnit`, округление до 2 знаков (`RoundingMode.HALF_UP`).
- **Если курс валюты не задан** (нет записей в `currency_rates` для небазовой валюты): `rateSet = false`, `rubPerUnit = null`, `rubEquivalent = null`, а в поле `rateNote` возвращается честная пометка `Курс <CODE> не задан — эквивалент в RUB недоступен`. При наличии курса `rateNote = null`, а `rateEffectiveAt` содержит дату/время курса (UTC, `LocalDateTime`).
- Валюты не удаляются и не меняются при изменении курса: установка нового курса добавляет запись в историю, и эквиваленты во всех карточках/списках объектов начинают считаться по новому текущему курсу.

## V4. Смена и бригада

`shifts` хранит объект, период и зафиксированную цену выхода в RUB. `shift_workers` связывает смену с клинером и хранит снимок его почасовой ставки. Уникальное ограничение `(shift_id, worker_id)` исключает повторное назначение.

Период задают `starts_at` и `ends_at`. Окончание должно быть позже начала. `exit_price_rub` хранит положительную цену, вычисленную при создании по действующему курсу. В `shift_workers.hourly_rate_snapshot` у каждого назначения своя неотрицательная ставка. При удалении смены внешний ключ `shift_workers.shift_id` предусматривает каскадное удаление назначений.

## V5. Фактическое время

В `shifts` добавлены `status` (изначально PLANNED) и `note` до 1000 символов. В `work_logs` каждая строка относится к конкретному назначению через `shift_worker_id`. Сервер фиксирует время UTC. `kind` принимает PRIMARY для обычной работы и REWORK для доработки. У открытого интервала `ended_at` равен NULL. У закрытого конец строго позже `started_at`. При отметке времени контроллер блокирует строку смены на время транзакции, поэтому проверка открытого интервала и запись отметки выполняются последовательно.

## V6. Задачи и фото

- `site_tasks` задаёт шаблон для объекта. Пункт содержит название до 200 символов и признак обязательности.
- При создании смены приложение копирует название и обязательность в `shift_tasks`. Поле `done` изначально равно FALSE. Отсутствие внешнего ключа на шаблон позволяет менять шаблон без пересмотра истории.
- В `shift_photos` каждая фотография связана со сменой и автором. Тип изображения хранится в `mime`, содержимое — в `content` типа BYTEA. Выдача идёт через защищённый маршрут, внешнего публичного URL у файла нет.

## V7. История проверки

Таблица `shift_reviews` хранит смену, проверившего пользователя, момент проверки UTC (`reviewed_at`), решение (`decision`) и замечание (`note`). У смены поле `note` очищается при приёмке, ранее записанное замечание остаётся в истории.

```mermaid
stateDiagram-v2
    [*] --> PLANNED
    PLANNED --> IN_PROGRESS : начало работы
    IN_PROGRESS --> SUBMITTED : сдача
    SUBMITTED --> REWORK : возврат с замечанием
    REWORK --> SUBMITTED : повторная сдача
    SUBMITTED --> APPROVED : приёмка
```

## V8. Ставки и расход материалов

| Таблица | Назначение и ограничения |
|---|---|
| `materials` | Название до 150 символов и единица до 30 символов. Цена за единицу в исходной валюте и в RUB |
| `worker_rates` | История введённых руководителем ставок конкретного клинера. При записи обновляется текущая ставка `users.hourly_rate` в RUB |
| `material_usage` | Фактический расход на смену. `qty` — положительное количество NUMERIC(12,3), `price` — снимок цены единицы в RUB, `recorded_by` — автор |

В `materials` и `worker_rates` поля `price` и `currency` описывают исходную сумму, а `rub` хранит положительный результат пересчёта с двумя десятичными знаками. Поле `rate_id` указывает на использованную версию курса. Для RUB ссылка пуста, множитель равен единице. Для иностранной валюты итог округляется по HALF_UP.

При расчёте труда используется ставка из назначения, при расчёте материалов — цена из фактического расхода. Складские остатки не ведутся. Отчёт строится по данным смен, отдельной таблицы доходов нет.


## Дополнение V10: финансовые снимки

`cleaning_objects.price_currency` хранит валюту цены независимо от текущей валюты договора. При изменении цены или договора объекта используется валюта выбранного договора. `shifts.source_price`, `source_currency`, `source_rate`, `source_rate_id` фиксируют исходные данные новой смены; для старых смен неизвестные значения остаются NULL. `exit_price_rub` не пересчитывается. В `material_usage.request_key` действует уникальность в пределах смены; старые записи могут иметь NULL.
