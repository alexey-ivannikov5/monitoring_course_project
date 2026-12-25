-- 14. Замени <TRACE_ID> идентификатором из строки trace фазы before.
-- В CQL тип uuid записывается без кавычек. Выдели один запрос и выполни.
SELECT session_id, coordinator, duration, request
FROM system_traces.sessions WHERE session_id = <TRACE_ID>;

SELECT source, source_elapsed, activity
FROM system_traces.events WHERE session_id = <TRACE_ID>;
