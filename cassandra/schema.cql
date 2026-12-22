CREATE KEYSPACE IF NOT EXISTS monitoring
WITH replication = {'class': 'NetworkTopologyStrategy', 'dc1': 3};

CREATE TABLE IF NOT EXISTS monitoring.readings_by_sensor_day (
    sensor_id bigint,
    reading_date date,
    recorded_at timestamp,
    reading decimal,
    config_rev text,
    rule text,
    threshold decimal,
    triggered boolean,
    PRIMARY KEY ((sensor_id, reading_date), recorded_at)
) WITH CLUSTERING ORDER BY (recorded_at DESC);

CREATE TABLE IF NOT EXISTS monitoring.probes (
    experiment text PRIMARY KEY, payload text
);
