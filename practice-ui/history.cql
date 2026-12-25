-- IDEA Database. Выделяй отдельный SELECT вместе с точкой с запятой.
-- 04. Состав ключа и репликация в dc1.
SELECT keyspace_name, replication FROM system_schema.keyspaces
WHERE keyspace_name = 'monitoring';

SELECT column_name, kind, position, type FROM system_schema.columns
WHERE keyspace_name = 'monitoring' AND table_name = 'readings_by_sensor_day';

-- 08. За 12:01 UTC ищи 38,5 °C. Порядок задаётся ключом кластеризации.
SELECT recorded_at, reading, threshold, triggered, config_rev
FROM monitoring.readings_by_sensor_day
WHERE sensor_id = 101 AND reading_date = '2026-12-21'
  AND recorded_at >= '2026-12-21T12:00:00.000Z'
  AND recorded_at <  '2026-12-21T12:03:00.000Z';

-- 09. Исходная нижняя граница у датчика влажности.
SELECT recorded_at, reading, threshold, triggered, config_rev
FROM monitoring.readings_by_sensor_day
WHERE sensor_id = 102 AND reading_date = '2026-12-21'
  AND recorded_at = '2026-12-21T12:10:00.000Z';

-- 10. У каждого запроса полный ключ партиции. Ожидается 6 и 24.
SELECT count(*) AS rows_dec_22 FROM monitoring.readings_by_sensor_day
WHERE sensor_id = 101 AND reading_date = '2026-12-22';

SELECT count(*) AS rows_dec_23 FROM monitoring.readings_by_sensor_day
WHERE sensor_id = 101 AND reading_date = '2026-12-23';
