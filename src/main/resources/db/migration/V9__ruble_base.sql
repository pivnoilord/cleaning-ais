-- Never relabel existing money. Use a fresh database for the Russian edition.
CREATE TABLE rub_migration_guard (
    records_found BIGINT CONSTRAINT requires_empty_financial_data CHECK (records_found = 0)
);
INSERT INTO rub_migration_guard
SELECT (SELECT count(*) FROM currency_rates)
     + (SELECT count(*) FROM contracts WHERE currency_code='KZT')
     + (SELECT count(*) FROM users WHERE hourly_rate IS NOT NULL)
     + (SELECT count(*) FROM shifts)
     + (SELECT count(*) FROM materials)
     + (SELECT count(*) FROM worker_rates);
DROP TABLE rub_migration_guard;

DELETE FROM currencies WHERE code='KZT';
UPDATE currencies SET is_base=TRUE WHERE code='RUB';
ALTER TABLE currency_rates RENAME COLUMN kzt_per_unit TO rub_per_unit;
ALTER TABLE shifts RENAME COLUMN exit_price_kzt TO exit_price_rub;
ALTER TABLE materials RENAME COLUMN kzt TO rub;
ALTER TABLE worker_rates RENAME COLUMN kzt TO rub;
