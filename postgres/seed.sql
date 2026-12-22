-- Однократная загрузка в пустую схему. Все данные вымышлены.
BEGIN;
INSERT INTO buildings(name, address) VALUES
    ('Корпус А', 'ул. Учебная, 1'), ('Корпус Б', 'ул. Учебная, 2');
INSERT INTO rooms(building_id, code) VALUES
    (1, '101'), (1, '202'), (2, '101'), (2, '303');
INSERT INTO sensor_types(code, name, unit) VALUES
    ('temperature', 'Температура', '°C'), ('humidity', 'Влажность', '%'),
    ('water_leak', 'Протечка', '0/1'), ('smoke', 'Задымление', '0/1');
INSERT INTO sensors(room_id, type_id, serial_number, active) VALUES
    (1, 1, 'T-001', true), (1, 2, 'H-001', true), (1, 3, 'W-001', true),
    (2, 1, 'T-002', true), (2, 4, 'S-002', true),
    (3, 1, 'T-003', true), (3, 2, 'H-003', false);
INSERT INTO users(login, display_name, role) VALUES
    ('admin', 'Алексей Орлов', 'ADMIN'), ('irina', 'Ирина Белова', 'OPERATOR'),
    ('oleg', 'Олег Котов', 'OPERATOR'), ('anna', 'Анна Миронова', 'OPERATOR');
INSERT INTO incidents(sensor_id, observed_at, measured_value, rule, threshold,
                      config_rev, resolved_at, resolved_by) VALUES
    (101, '2026-11-30 23:55Z', 37, 'ABOVE', 35, '1-demo', '2026-12-01 00:10Z', 2),
    (101, '2026-12-02 09:00Z', 36, 'ABOVE', 35, '1-demo', '2026-12-02 09:20Z', 2),
    (101, '2026-12-04 10:00Z', 39, 'ABOVE', 35, '1-demo', '2026-12-04 10:40Z', 3),
    (102, '2026-12-05 11:00Z', 18, 'BELOW', 20, '1-demo', '2026-12-05 11:30Z', 2),
    (103, '2026-12-06 12:00Z', 1, 'EQUAL', 1, '1-demo', '2026-12-06 12:10Z', 3),
    (104, '2026-12-07 13:00Z', 38, 'ABOVE', 35, '2-demo', NULL, NULL),
    (105, '2026-12-08 14:00Z', 1, 'EQUAL', 1, '1-demo', '2026-12-08 14:50Z', 2),
    (106, '2026-12-09 15:00Z', 37, 'ABOVE', 35, '1-demo', NULL, NULL);
COMMIT;
