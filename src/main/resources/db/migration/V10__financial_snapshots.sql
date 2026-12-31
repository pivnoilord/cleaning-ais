-- Existing object prices retain the currency of their contract at migration time.
ALTER TABLE cleaning_objects ADD COLUMN price_currency VARCHAR(3);
UPDATE cleaning_objects SET price_currency=(SELECT currency_code FROM contracts WHERE contracts.id=cleaning_objects.contract_id);
ALTER TABLE cleaning_objects ALTER COLUMN price_currency SET NOT NULL;
ALTER TABLE cleaning_objects ADD CONSTRAINT fk_object_price_currency FOREIGN KEY (price_currency) REFERENCES currencies(code);
-- Legacy shifts have only a RUB snapshot. Do not invent original prices or rates.
ALTER TABLE shifts ADD COLUMN source_price NUMERIC(14,2);
ALTER TABLE shifts ADD COLUMN source_currency VARCHAR(3) REFERENCES currencies(code);
ALTER TABLE shifts ADD COLUMN source_rate NUMERIC(20,8);
ALTER TABLE shifts ADD COLUMN source_rate_id BIGINT REFERENCES currency_rates(id);
ALTER TABLE material_usage ADD COLUMN request_key VARCHAR(36);
CREATE UNIQUE INDEX uq_material_usage_request ON material_usage(shift_id,request_key);
