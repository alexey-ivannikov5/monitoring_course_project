-- Выполнять на исходных фикстурах. ROLLBACK сохраняет строки, но не номера sequence.
BEGIN;
DO $$
DECLARE
    first_id bigint;
    second_id bigint;
BEGIN
    IF (SELECT count(*) FROM incidents) <> 8 OR
       (SELECT count(*) FROM incidents WHERE resolved_at IS NULL) <> 2 THEN
        RAISE EXCEPTION 'Ожидалось 8 инцидентов, из них 2 открытых';
    END IF;
    first_id := register_incident(101, '2026-12-21 12:00Z', 38.5, 'ABOVE', 35, '2-demo');
    IF first_id IS NULL THEN RAISE EXCEPTION 'Инцидент не создан'; END IF;
    IF register_incident(101, '2026-12-21 12:00Z', 38.5, 'ABOVE', 35, '2-demo') IS NOT NULL
       OR register_incident(101, '2026-12-21 12:01Z', 39, 'ABOVE', 35, '2-demo') IS NOT NULL
    THEN RAISE EXCEPTION 'Дубль активного инцидента'; END IF;
    BEGIN
        UPDATE incidents SET resolved_at = '2026-12-21 12:05Z' WHERE id = first_id;
        RAISE EXCEPTION 'Удалось закрыть без ответственного';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
    BEGIN
        UPDATE incidents SET resolved_at = '2026-12-21 11:59Z', resolved_by = 2 WHERE id = first_id;
        RAISE EXCEPTION 'Дата закрытия предшествует измерению';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
    UPDATE incidents SET resolved_at = '2026-12-21 12:05Z', resolved_by = 2
    WHERE id = first_id AND resolved_at IS NULL;
    IF register_incident(101, '2026-12-21 12:01Z', 39, 'ABOVE', 35, '2-demo') IS NOT NULL
    THEN RAISE EXCEPTION 'Опоздавшее событие создало инцидент'; END IF;
    BEGIN
        PERFORM register_incident(101, '2026-12-21 12:06Z', 35, 'ABOVE', 35, '2-demo');
        RAISE EXCEPTION 'Равенство ошибочно принято за превышение';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
    second_id := register_incident(101, '2026-12-21 12:07Z', 37, 'ABOVE', 35, '2-demo');
    IF second_id IS NULL OR first_id = second_id THEN RAISE EXCEPTION 'Нет нового инцидента'; END IF;
    BEGIN
        PERFORM register_incident(107, '2026-12-21 12:00Z', 10, 'BELOW', 20, '1-demo');
        RAISE EXCEPTION 'Принято измерение от отключённого датчика';
    EXCEPTION WHEN invalid_parameter_value THEN NULL;
    END;
    BEGIN
        DELETE FROM rooms WHERE id = 1;
        RAISE EXCEPTION 'Удалено занятое помещение';
    EXCEPTION WHEN foreign_key_violation THEN NULL;
    END;
    BEGIN
        INSERT INTO incidents(sensor_id, observed_at, measured_value, rule, threshold, config_rev)
        VALUES (101, '2026-12-21 12:08Z', 39, 'ABOVE', 35, '2-demo');
        RAISE EXCEPTION 'Индекс пропустил вторую открытую запись';
    EXCEPTION WHEN unique_violation THEN NULL;
    END;
END $$;
SELECT 'OK' AS checks;
ROLLBACK;
