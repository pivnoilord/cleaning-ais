-- Учебный сценарий этапа 9. Выполняется после создания демопользователей.
DO $$
DECLARE
  boss bigint;
  first_worker bigint;
  second_worker bigint;
  client_id_new bigint;
  contract_id_new bigint;
  site bigint;
  shift_id_new bigint;
  soap bigint;
  fixture record;
  slot record;
  demo_time timestamp := date_trunc('minute', current_timestamp AT TIME ZONE 'UTC');
BEGIN
  SELECT id INTO STRICT boss FROM users WHERE login = 'manager' AND role = 'MANAGER';
  SELECT id INTO STRICT first_worker FROM users WHERE login = 'cleaner' AND role = 'CLEANER';
  INSERT INTO users(login, password_hash, full_name, role, hourly_rate)
    SELECT 'cleaner2', password_hash, 'Клинер 2', 'CLEANER', 500 FROM users WHERE id = first_worker
    RETURNING id INTO second_worker;

  INSERT INTO materials(name, unit, price, currency, rub)
    VALUES ('Средство для пола', 'л', 100, 'RUB', 100) RETURNING id INTO soap;

  FOR fixture IN SELECT * FROM (VALUES
    ('ООО «Север Офис»', 'office@example.invalid', 'AIS-DEMO-1800', 'Северный офис', 'Учебный корпус, 1', 120, 1800),
    ('Кафе «Утро»', 'cafe@example.invalid', 'AIS-DEMO-CAFE', 'Зал кафе', 'Учебный корпус, 2', 75, 1400),
    ('Студия «Линия»', 'studio@example.invalid', 'AIS-DEMO-STUDIO', 'Зал студии', 'Учебный корпус, 3', 95, 1600)
  ) AS sites(client_name, email, contract_number, site_name, address, area, price)
  LOOP
    INSERT INTO clients(name, email) VALUES (fixture.client_name, fixture.email) RETURNING id INTO client_id_new;
    INSERT INTO contracts(client_id, number, currency_code, starts_on, ends_on)
      VALUES (client_id_new, fixture.contract_number, 'RUB', current_date - 30, current_date + 365)
      RETURNING id INTO contract_id_new;
    INSERT INTO cleaning_objects(contract_id, name, address, area_sqm, exit_price, price_currency)
      VALUES (contract_id_new, fixture.site_name, fixture.address, fixture.area, fixture.price, 'RUB') RETURNING id INTO site;
    INSERT INTO site_tasks(object_id, name, mandatory) VALUES (site, 'Вымыть пол', true);

    FOR slot IN SELECT * FROM (VALUES
      ('AIS-DEMO-1800', 'APPROVED', interval '-1 day'),
      ('AIS-DEMO-1800', 'PLANNED', interval '1 day'),
      ('AIS-DEMO-CAFE', 'IN_PROGRESS', interval '-15 minutes'),
      ('AIS-DEMO-STUDIO', 'REWORK', interval '-3 hours')
    ) AS shifts_demo(contract_number, status, starts_in)
    WHERE shifts_demo.contract_number = fixture.contract_number
    LOOP
      INSERT INTO shifts(object_id, starts_at, ends_at, exit_price_rub, status, note, source_price, source_currency, source_rate)
        VALUES (site, demo_time + slot.starts_in, demo_time + slot.starts_in + interval '1 hour', fixture.price, slot.status,
          CASE WHEN slot.status = 'REWORK' THEN 'Повторно вымойте пол у входа.' END, fixture.price, 'RUB', 1)
        RETURNING id INTO shift_id_new;
      INSERT INTO shift_workers(shift_id, worker_id, hourly_rate_snapshot)
        VALUES (shift_id_new, first_worker, CASE WHEN fixture.contract_number = 'AIS-DEMO-1800' THEN 500 ELSE 1500 END);
      IF fixture.contract_number = 'AIS-DEMO-1800' THEN
        INSERT INTO shift_workers(shift_id, worker_id, hourly_rate_snapshot) VALUES (shift_id_new, second_worker, 500);
      END IF;
      INSERT INTO shift_tasks(shift_id, name, mandatory, done)
        VALUES (shift_id_new, 'Вымыть пол', true, slot.status IN ('APPROVED', 'REWORK'));

      IF slot.status <> 'PLANNED' THEN
        INSERT INTO work_logs(shift_worker_id, started_at, ended_at, kind)
          SELECT id, demo_time + slot.starts_in,
            CASE WHEN slot.status <> 'IN_PROGRESS' THEN demo_time + slot.starts_in + interval '1 hour' END,
            'PRIMARY' FROM shift_workers WHERE shift_id = shift_id_new;
      END IF;
      IF slot.status IN ('APPROVED', 'REWORK') THEN
        INSERT INTO shift_reviews(shift_id, reviewer, reviewed_at, decision, note)
          SELECT id, boss, demo_time + slot.starts_in + interval '65 minutes', status, note
          FROM shifts WHERE id = shift_id_new;
      END IF;
      IF slot.status = 'APPROVED' THEN
        INSERT INTO material_usage(shift_id, material_id, qty, price, recorded_by)
          VALUES (shift_id_new, soap, 2, 100, boss);
      END IF;
    END LOOP;
  END LOOP;
END $$;
