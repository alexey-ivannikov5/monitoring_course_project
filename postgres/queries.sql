SET TIME ZONE 'UTC';

-- 1. Где сейчас требуется вмешательство?
SELECT b.name AS building, r.code AS room, s.serial_number, t.name AS type_name,
       i.measured_value, t.unit, i.rule, i.threshold, i.observed_at
FROM incidents i
JOIN sensors s ON s.id = i.sensor_id
JOIN sensor_types t ON t.id = s.type_id
JOIN rooms r ON r.id = s.room_id
JOIN buildings b ON b.id = r.building_id
WHERE i.resolved_at IS NULL
ORDER BY i.observed_at, i.id;

-- 2. Сколько инцидентов началось в декабре в каждой серверной, включая нули?
SELECT b.name AS building, r.code AS room, count(i.id) AS incident_count
FROM buildings b JOIN rooms r ON r.building_id = b.id
LEFT JOIN sensors s ON s.room_id = r.id
LEFT JOIN incidents i ON i.sensor_id = s.id
    AND i.observed_at >= '2026-12-01 00:00Z'
    AND i.observed_at < '2027-01-01 00:00Z'
GROUP BY b.name, r.code ORDER BY b.name, r.code;

-- 3. Сколько минут в среднем проходит от измерения до закрытия по типам?
SELECT t.code, count(*) AS resolved_count,
       round(avg(extract(epoch FROM i.resolved_at - i.observed_at)) / 60, 1) AS avg_minutes
FROM incidents i JOIN sensors s ON s.id = i.sensor_id
JOIN sensor_types t ON t.id = s.type_id
WHERE i.resolved_at IS NOT NULL GROUP BY t.code ORDER BY t.code;

-- 4. Пять датчиков с наибольшим числом инцидентов за весь период.
SELECT s.serial_number, count(*) AS incident_count
FROM incidents i JOIN sensors s ON s.id = i.sensor_id
GROUP BY s.serial_number ORDER BY incident_count DESC, s.serial_number LIMIT 5;

-- 5. В каких помещениях нет ни одного активного датчика?
SELECT b.name AS building, r.code AS room
FROM rooms r JOIN buildings b ON b.id = r.building_id
WHERE NOT EXISTS (SELECT 1 FROM sensors s WHERE s.room_id = r.id AND s.active)
ORDER BY b.name, r.code;

-- 6. Сколько инцидентов закрыл каждый оператор за всё время?
SELECT u.login, count(i.id) AS resolved_count
FROM users u LEFT JOIN incidents i ON i.resolved_by = u.id
WHERE u.role = 'OPERATOR' GROUP BY u.login ORDER BY resolved_count DESC, u.login;
