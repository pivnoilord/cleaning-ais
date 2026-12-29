CREATE TABLE clients (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    phone VARCHAR(32) NULL,
    email VARCHAR(120) NULL,
    CONSTRAINT ck_clients_name_not_blank CHECK (length(trim(name)) > 0)
);

CREATE TABLE contracts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    client_id BIGINT NOT NULL REFERENCES clients(id),
    number VARCHAR(64) NOT NULL,
    currency_code VARCHAR(3) NOT NULL REFERENCES currencies(code),
    starts_on DATE NOT NULL,
    ends_on DATE NOT NULL,
    CONSTRAINT uq_contracts_number UNIQUE (number),
    CONSTRAINT ck_contracts_number_not_blank CHECK (length(trim(number)) > 0),
    CONSTRAINT ck_contracts_period CHECK (ends_on >= starts_on)
);

CREATE INDEX idx_contracts_client ON contracts (client_id);

CREATE TABLE cleaning_objects (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    contract_id BIGINT NOT NULL REFERENCES contracts(id),
    name VARCHAR(200) NOT NULL,
    address VARCHAR(300) NOT NULL,
    area_sqm NUMERIC(10,2) NULL,
    exit_price NUMERIC(14,2) NOT NULL,
    CONSTRAINT ck_cleaning_objects_area_positive CHECK (area_sqm IS NULL OR area_sqm > 0),
    CONSTRAINT ck_cleaning_objects_exit_price_positive CHECK (exit_price > 0),
    CONSTRAINT ck_cleaning_objects_name_not_blank CHECK (length(trim(name)) > 0),
    CONSTRAINT ck_cleaning_objects_address_not_blank CHECK (length(trim(address)) > 0)
);

CREATE INDEX idx_cleaning_objects_contract ON cleaning_objects (contract_id);
