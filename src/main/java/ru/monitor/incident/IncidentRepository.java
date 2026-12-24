package ru.monitor.incident;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.monitor.reading.Reading;

@Repository
public class IncidentRepository {
    private final JdbcTemplate db;

    IncidentRepository(JdbcTemplate db) {
        this.db = db;
    }

    public Long register(Reading reading) {
        return db.queryForObject("SELECT register_incident(?,?,?,?,?,?)", Long.class,
                reading.sensorId(), Timestamp.from(reading.at()), reading.value(),
                reading.rule(), reading.threshold(), reading.rev());
    }

    List<Map<String, Object>> findAll(boolean openOnly) {
        return db.queryForList("""
            SELECT i.*,s.serial_number,b.name AS building,r.code AS room FROM incidents i
            JOIN sensors s ON s.id=i.sensor_id JOIN rooms r ON r.id=s.room_id
            JOIN buildings b ON b.id=r.building_id WHERE NOT ? OR i.resolved_at IS NULL
            ORDER BY i.observed_at DESC LIMIT 200
            """, openOnly);
    }

    boolean resolve(long id, long operatorId, Instant at) {
        Timestamp time = Timestamp.from(at);
        return db.update("""
            UPDATE incidents SET resolved_at=?,resolved_by=?
            WHERE id=? AND resolved_at IS NULL AND observed_at<=?
            AND EXISTS (SELECT 1 FROM users WHERE id=? AND role='OPERATOR')
            """, time, operatorId, id, time, operatorId) != 0;
    }
}
