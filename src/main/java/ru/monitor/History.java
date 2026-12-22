package ru.monitor;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.*;
import static com.datastax.oss.driver.api.core.DefaultConsistencyLevel.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
class History {
    record Reading(long sensorId, Instant at, BigDecimal value, String rev, String rule,
                   BigDecimal threshold, boolean triggered) {}
    private final CqlSession session;
    private final PreparedStatement find, insert, range;

    History(CqlSession session) {
        this.session = session;
        String select = "SELECT * FROM readings_by_sensor_day WHERE sensor_id=? AND reading_date=? ";
        find = session.prepare(select+"AND recorded_at=?");
        range = session.prepare(select+"AND recorded_at>=? AND recorded_at<? LIMIT 1001");
        insert = session.prepare("""
            INSERT INTO readings_by_sensor_day
              (sensor_id,reading_date,recorded_at,reading,config_rev,rule,threshold,triggered)
            VALUES (?,?,?,?,?,?,?,?) IF NOT EXISTS
            """);
    }

    static LocalDate day(Instant time) { return time.atZone(ZoneOffset.UTC).toLocalDate(); }

    private Reading read(Row row) {
        return new Reading(row.getLong("sensor_id"),row.getInstant("recorded_at"),
            row.getBigDecimal("reading"),row.getString("config_rev"),row.getString("rule"),
            row.getBigDecimal("threshold"),row.getBoolean("triggered"));
    }

    Reading get(long id, Instant time) {
        Row row = session.execute(find.bind(id,day(time),time).setConsistencyLevel(LOCAL_QUORUM)).one();
        return row == null ? null : read(row);
    }

    // LWT: одновременные повторы не могут заменить исходную ревизию.
    boolean save(Reading r) {
        return session.execute(insert.bind(r.sensorId(),day(r.at()),r.at(),r.value(),r.rev(),
                r.rule(),r.threshold(),r.triggered()).setConsistencyLevel(LOCAL_QUORUM)
                .setSerialConsistencyLevel(LOCAL_SERIAL)).wasApplied();
    }

    List<Reading> between(long id, Instant start, Instant end) {
        Policy.require(start.isBefore(end) && Duration.between(start,end).compareTo(Duration.ofDays(7))<=0,
                "Выберите период до семи суток");
        List<Reading> result = new ArrayList<>();
        for (LocalDate d=day(end.minusMillis(1)); !d.isBefore(day(start)); d=d.minusDays(1)) {
            for (Row row:session.execute(range.bind(id,d,start,end).setConsistencyLevel(LOCAL_QUORUM))) {
                Policy.require(result.size()<1000, "Более 1000 строк, сократите период");
                result.add(read(row));
            }
        }
        return result;
    }
}
