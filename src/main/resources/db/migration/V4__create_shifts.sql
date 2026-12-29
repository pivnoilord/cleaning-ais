CREATE TABLE shifts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    object_id BIGINT NOT NULL REFERENCES cleaning_objects(id),
    starts_at TIMESTAMP NOT NULL,
    ends_at TIMESTAMP NOT NULL,
    exit_price_kzt NUMERIC(14,2) NOT NULL,
    CONSTRAINT ck_shifts_period CHECK (ends_at > starts_at),
    CONSTRAINT ck_shifts_price CHECK (exit_price_kzt > 0)
);
CREATE INDEX idx_shifts_object_time ON shifts(object_id, starts_at);

CREATE TABLE shift_workers (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    shift_id BIGINT NOT NULL REFERENCES shifts(id) ON DELETE CASCADE,
    worker_id BIGINT NOT NULL REFERENCES users(id),
    hourly_rate_snapshot NUMERIC(12,2) NOT NULL,
    CONSTRAINT uq_shift_workers UNIQUE(shift_id, worker_id),
    CONSTRAINT ck_shift_workers_rate CHECK (hourly_rate_snapshot >= 0)
);
CREATE INDEX idx_shift_workers_worker ON shift_workers(worker_id);
