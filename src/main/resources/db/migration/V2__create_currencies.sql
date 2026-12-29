CREATE TABLE currencies (
    code VARCHAR(3) PRIMARY KEY,
    symbol VARCHAR(8) NOT NULL,
    name VARCHAR(32) NOT NULL,
    is_base BOOLEAN NOT NULL DEFAULT FALSE
);

INSERT INTO currencies (code, symbol, name, is_base) VALUES ('KZT', '₸', 'Тенге', TRUE);
INSERT INTO currencies (code, symbol, name, is_base) VALUES ('RUB', '₽', 'Рубль', FALSE);
INSERT INTO currencies (code, symbol, name, is_base) VALUES ('USD', '$', 'Доллар', FALSE);
INSERT INTO currencies (code, symbol, name, is_base) VALUES ('EUR', '€', 'Евро', FALSE);
INSERT INTO currencies (code, symbol, name, is_base) VALUES ('CNY', '¥', 'Юань', FALSE);

CREATE TABLE currency_rates (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    currency_code VARCHAR(3) NOT NULL REFERENCES currencies(code),
    kzt_per_unit NUMERIC(20,8) NOT NULL,
    effective_at TIMESTAMP NOT NULL,
    changed_by BIGINT NOT NULL REFERENCES users(id),
    CONSTRAINT ck_currency_rates_positive CHECK (kzt_per_unit > 0)
);

CREATE INDEX idx_currency_rates_code_effective_at ON currency_rates (currency_code, effective_at DESC);
