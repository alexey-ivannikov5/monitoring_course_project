-- Пример регистрации нового оборудования на учебном стенде.
-- Повтор безопасен. Для отключения установите active=false.
BEGIN;
INSERT INTO rooms(building_id,code) VALUES (1,'404') ON CONFLICT DO NOTHING;
INSERT INTO sensors(room_id,type_id,serial_number,active)
SELECT r.id,t.id,'T-004',false FROM rooms r CROSS JOIN sensor_types t
WHERE r.building_id=1 AND r.code='404' AND t.code='temperature'
ON CONFLICT DO NOTHING;
SELECT id,serial_number,active FROM sensors WHERE serial_number='T-004';
COMMIT;
