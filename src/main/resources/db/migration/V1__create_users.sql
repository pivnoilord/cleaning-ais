CREATE TABLE users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    login VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    role VARCHAR(16) NOT NULL,
    hourly_rate NUMERIC(12,2) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_users_role CHECK (role IN ('MANAGER','CLEANER')),
    CONSTRAINT ck_users_hourly_rate_non_negative CHECK (hourly_rate IS NULL OR hourly_rate >= 0),
    CONSTRAINT ck_users_cleaner_hourly_rate CHECK (
        (role = 'CLEANER' AND hourly_rate IS NOT NULL) OR
        (role = 'MANAGER' AND hourly_rate IS NULL)
    )
);
