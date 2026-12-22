package ru.monitor;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.sql.Timestamp;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
import static ru.monitor.Policy.require;

@RestController
class Monitoring {
    private final History history;
    private final JdbcTemplate db;
    private final RestClient couch;
    Monitoring(History history, JdbcTemplate db, RestClient couch) {
        this.history=history; this.db=db; this.couch=couch;
    }

    @GetMapping("/sensors")
    List<Map<String,Object>> sensors() {
        return db.queryForList("""
            SELECT s.id,s.serial_number,s.active,t.code AS type,t.unit,b.name AS building,r.code AS room
            FROM sensors s JOIN sensor_types t ON t.id=s.type_id
            JOIN rooms r ON r.id=s.room_id JOIN buildings b ON b.id=r.building_id ORDER BY s.id
            """);
    }

    private String type(long id) {
        var codes=db.queryForList("""
            SELECT t.code FROM sensors s JOIN sensor_types t ON t.id=s.type_id
            WHERE s.id=? AND s.active
            """,String.class,id);
        if (codes.isEmpty()) throw new ResponseStatusException(NOT_FOUND,"Датчик отсутствует или отключён");
        return codes.getFirst();
    }

    @GetMapping("/configs/{id}")
    ObjectNode config(@PathVariable long id) {
        type(id);
        return document(id);
    }

    private ObjectNode document(long id) {
        return couch.get().uri("/configs/sensor:"+id).retrieve().body(ObjectNode.class);
    }

    @PutMapping("/configs/{id}")
    ObjectNode change(@PathVariable long id,@RequestBody ObjectNode doc) {
        Policy.parse(type(id),doc);
        require(doc.path("_id").asText().equals("sensor:"+id) && !doc.path("_rev").asText().isBlank(),
                "Нужен исходный документ с _id и _rev");
        doc.retain("_id","_rev","type","intervalSeconds","limits","alarm");
        return couch.put().uri("/configs/sensor:"+id).contentType(MediaType.APPLICATION_JSON)
                .body(doc).retrieve().body(ObjectNode.class);
    }

    record Input(long sensorId, Instant at, BigDecimal value) {}
    record Receipt(History.Reading reading, boolean repeated, Long newIncidentId) {}

    private static void validateTime(Instant at) {
        require(at!=null && at.getNano()%1_000_000==0 && !at.isBefore(Instant.EPOCH)
                && at.isBefore(Instant.parse("2100-01-01T00:00:00Z")), "Требуется время с точностью до мс в 1970–2099 гг.");
    }

    @PostMapping("/readings")
    Receipt accept(@RequestBody Input input) {
        long id=input.sensorId();
        Instant time=input.at();
        validateTime(time);
        Policy.number(input.value());
        String type=type(id);
        var reading=history.get(id,time);
        boolean repeated=reading!=null;
        if (reading==null) {
            var doc=document(id);
            var decision=Policy.parse(type,doc).apply(input.value());
            reading=new History.Reading(id,time,input.value(),doc.get("_rev").asText(),
                    decision.rule(),decision.threshold(),decision.triggered());
            if (!history.save(reading)) {
                repeated=true;
                reading=history.get(id,time);
                if (reading==null) throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Повторите запрос");
            }
        }
        if (reading.value().compareTo(input.value())!=0)
            throw new ResponseStatusException(CONFLICT,"В эту миллисекунду уже записано другое значение");
        Long incident=null;
        if (reading.triggered()) {
            incident=db.queryForObject("SELECT register_incident(?,?,?,?,?,?)",Long.class,
                id, Timestamp.from(time),reading.value(),reading.rule(),reading.threshold(),reading.rev());
        }
        return new Receipt(reading,repeated,incident);
    }

    @GetMapping("/readings")
    List<History.Reading> history(@RequestParam long sensorId,@RequestParam Instant from,@RequestParam Instant to) {
        validateTime(from); validateTime(to);
        return history.between(sensorId,from,to);
    }

    @GetMapping("/incidents")
    List<Map<String,Object>> incidents(@RequestParam(defaultValue="false") boolean openOnly) {
        return db.queryForList("""
            SELECT i.*,s.serial_number,b.name AS building,r.code AS room FROM incidents i
            JOIN sensors s ON s.id=i.sensor_id JOIN rooms r ON r.id=s.room_id
            JOIN buildings b ON b.id=r.building_id WHERE NOT ? OR i.resolved_at IS NULL
            ORDER BY i.observed_at DESC LIMIT 200
            """,openOnly);
    }

    record Close(long operatorId, Instant at) {}
    @PostMapping("/incidents/{id}/resolve")
    Map<String,Long> close(@PathVariable long id,@RequestBody Close body) {
        validateTime(body.at());
        int count=db.update("""
            UPDATE incidents SET resolved_at=?,resolved_by=?
            WHERE id=? AND resolved_at IS NULL AND observed_at<=?
            AND EXISTS (SELECT 1 FROM users WHERE id=? AND role='OPERATOR')
            """,Timestamp.from(body.at()),body.operatorId(),id,Timestamp.from(body.at()),body.operatorId());
        if (count==0) throw new ResponseStatusException(CONFLICT,"Проверьте оператора, инцидент и время закрытия");
        return Map.of("resolved",id);
    }

    @ExceptionHandler(HttpClientErrorException.Conflict.class)
    ResponseEntity<String> stale() { return ResponseEntity.status(CONFLICT).body("Обновите ревизию документа"); }

    @ExceptionHandler({RestClientException.class,org.springframework.dao.DataAccessException.class,
                       com.datastax.oss.driver.api.core.DriverException.class})
    ResponseEntity<String> unavailable(Exception e) {
        org.slf4j.LoggerFactory.getLogger(Monitoring.class).warn("Storage operation failed",e);
        return ResponseEntity.status(SERVICE_UNAVAILABLE).body("Хранилище недоступно. Повторите тот же запрос.");
    }
}
