package ru.monitor.sensor;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Repository
public class SensorRepository {
    private final JdbcTemplate db;

    SensorRepository(JdbcTemplate db) {
        this.db = db;
    }

    List<Map<String, Object>> findAll() {
        return db.queryForList("""
            SELECT s.id,s.serial_number,s.active,t.code AS type,t.unit,b.name AS building,r.code AS room
            FROM sensors s JOIN sensor_types t ON t.id=s.type_id
            JOIN rooms r ON r.id=s.room_id JOIN buildings b ON b.id=r.building_id ORDER BY s.id
            """);
    }

    public String activeType(long id) {
        var codes = db.queryForList("""
            SELECT t.code FROM sensors s JOIN sensor_types t ON t.id=s.type_id
            WHERE s.id=? AND s.active
            """, String.class, id);
        if (codes.isEmpty()) {
            throw new ResponseStatusException(NOT_FOUND, "Датчик отсутствует или отключён");
        }
        return codes.getFirst();
    }
}
