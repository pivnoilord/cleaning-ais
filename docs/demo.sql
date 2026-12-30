-- Только для отдельной демонстрационной БД после APP_DEMO_SEED.
DO $$
DECLARE
  boss bigint;
  first_worker bigint;
  second_worker bigint;
  site bigint;
  client bigint;
  agreement bigint;
  finished bigint;
  planned bigint;
  soap bigint;
BEGIN
  SELECT id INTO STRICT boss FROM users WHERE login='manager' AND role='MANAGER';
  SELECT id INTO STRICT first_worker FROM users WHERE login='cleaner' AND role='CLEANER';
  IF EXISTS (SELECT 1 FROM contracts WHERE number='AIS-DEMO-1800') THEN RETURN; END IF;
  INSERT INTO users(login,password_hash,full_name,role,hourly_rate)
    SELECT 'cleaner2',password_hash,'Клинер 2','CLEANER',500 FROM users WHERE id=first_worker RETURNING id INTO second_worker;
  INSERT INTO clients(name) VALUES ('Демо') RETURNING id INTO client;
  INSERT INTO contracts(client_id,number,currency_code,starts_on,ends_on)
    VALUES(client,'AIS-DEMO-1800','KZT',current_date-1,current_date+365) RETURNING id INTO agreement;
  INSERT INTO cleaning_objects(contract_id,name,address,exit_price)
    VALUES(agreement,'Демо · Офис','Учебный корпус',1800) RETURNING id INTO site;
  INSERT INTO shifts(object_id,starts_at,ends_at,exit_price_kzt,status)
    VALUES(site,current_date+time '08:00',current_date+time '09:00',1800,'APPROVED') RETURNING id INTO finished;
  INSERT INTO shifts(object_id,starts_at,ends_at,exit_price_kzt)
    VALUES(site,current_date+time '14:00',current_date+time '15:00',1800) RETURNING id INTO planned;
  INSERT INTO shift_workers(shift_id,worker_id,hourly_rate_snapshot)
    VALUES(finished,first_worker,500),(finished,second_worker,500),(planned,first_worker,500),(planned,second_worker,500);
  INSERT INTO work_logs(shift_worker_id,started_at,ended_at,kind)
    SELECT id,current_date+time '08:00',current_date+time '09:00','PRIMARY' FROM shift_workers WHERE shift_id=finished;
  INSERT INTO shift_reviews(shift_id,reviewer,reviewed_at,decision) VALUES(finished,boss,current_date+time '09:05','APPROVED');
  INSERT INTO site_tasks(object_id,name,mandatory) VALUES(site,'Вымыть пол',true);
  INSERT INTO shift_tasks(shift_id,name,mandatory,done) VALUES(finished,'Вымыть пол',true,true),(planned,'Вымыть пол',true,false);
  INSERT INTO materials(name,unit,price,currency,kzt) VALUES('Средство','л',100,'KZT',100) RETURNING id INTO soap;
  INSERT INTO material_usage(shift_id,material_id,qty,price,recorded_by) VALUES(finished,soap,2,100,boss);
END $$;
