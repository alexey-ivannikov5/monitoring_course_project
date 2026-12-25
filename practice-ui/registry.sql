-- DBeaver, PostgreSQL, база monitoring. Выбирай по одному запросу.
-- 05. До регистрации и приёма измерений. Ожидается 7, 8, 2.
SELECT (SELECT count(*) FROM sensors) AS sensors,
       count(*) AS incidents,
       count(*) FILTER (WHERE resolved_at IS NULL) AS opened
FROM incidents;

-- 05. Все шесть исходных отчётов находятся в postgres/queries.sql.
-- 06. Уникальность для открытых обращений и проверки допустимости закрытия.
SELECT indexdef FROM pg_indexes
WHERE schemaname = 'public' AND indexname = 'one_open_incident';

SELECT conname, pg_get_constraintdef(oid) AS definition
FROM pg_constraint
WHERE conrelid = 'public.incidents'::regclass AND contype = 'c'
ORDER BY conname;

-- 07. Запусти до и после закрытия. Время явно показано в UTC.
SELECT i.id, s.serial_number, b.name AS building, r.code AS room,
       i.measured_value, i.threshold, i.resolved_at AT TIME ZONE 'UTC' AS closed_utc,
       u.display_name AS operator
FROM incidents i
JOIN sensors s ON s.id = i.sensor_id
JOIN rooms r ON r.id = s.room_id
JOIN buildings b ON b.id = r.building_id
LEFT JOIN users u ON u.id = i.resolved_by
WHERE i.sensor_id = 101 AND i.observed_at = TIMESTAMPTZ '2026-12-21 12:01:00+00';

-- 08. Компактная выборка для рисунка 16 и таблицы 17.
SELECT id, sensor_id, observed_at AT TIME ZONE 'UTC' AS time_utc,
       measured_value, threshold, config_rev, resolved_by
FROM incidents
WHERE sensor_id = 101
  AND observed_at >= TIMESTAMPTZ '2026-12-21 12:00:00+00'
  AND observed_at <  TIMESTAMPTZ '2026-12-21 12:03:00+00';

-- 09. Ровно одна строка после восстановления. До опыта строк нет.
SELECT id, sensor_id, measured_value, rule, threshold, config_rev
FROM incidents
WHERE sensor_id = 102 AND observed_at = TIMESTAMPTZ '2026-12-21 12:10:00+00';

-- 11. Контроль номера и активности. Повтор не должен создавать вторую строку.
SELECT s.id, s.serial_number, s.active, r.code AS room, 'sensor:' || s.id AS document_id
FROM sensors s JOIN rooms r ON r.id = s.room_id
WHERE s.serial_number = 'T-004';
