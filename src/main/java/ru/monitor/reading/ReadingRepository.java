package ru.monitor.reading;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.PreparedStatement;
import com.datastax.oss.driver.api.core.cql.Row;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;

import static com.datastax.oss.driver.api.core.DefaultConsistencyLevel.LOCAL_QUORUM;
import static com.datastax.oss.driver.api.core.DefaultConsistencyLevel.LOCAL_SERIAL;
import static ru.monitor.validation.InputValidation.require;

@Repository
class ReadingRepository {
    private final CqlSession session;
    private final PreparedStatement find, insert, range;

    ReadingRepository(CqlSession session) {
        this.session = session;
        String select = "SELECT * FROM readings_by_sensor_day WHERE sensor_id=? AND reading_date=? ";
        find = session.prepare(select + "AND recorded_at=?");
        range = session.prepare(select + "AND recorded_at>=? AND recorded_at<? LIMIT 1001");
        insert = session.prepare("""
            INSERT INTO readings_by_sensor_day
              (sensor_id,reading_date,recorded_at,reading,config_rev,rule,threshold,triggered)
            VALUES (?,?,?,?,?,?,?,?) IF NOT EXISTS
            """);
    }

    static LocalDate day(Instant time) {
        return time.atZone(ZoneOffset.UTC).toLocalDate();
    }

    private Reading read(Row row) {
        return new Reading(row.getLong("sensor_id"), row.getInstant("recorded_at"),
            row.getBigDecimal("reading"), row.getString("config_rev"), row.getString("rule"),
            row.getBigDecimal("threshold"), row.getBoolean("triggered"));
    }

    Reading get(long id, Instant time) {
        Row row = session.execute(find.bind(id, day(time), time).setConsistencyLevel(LOCAL_QUORUM)).one();
        return row == null ? null : read(row);
    }

    // LWT: одновременные повторы не могут заменить исходную ревизию.
    boolean save(Reading reading) {
        return session.execute(insert.bind(reading.sensorId(), day(reading.at()), reading.at(), reading.value(), reading.rev(),
                reading.rule(), reading.threshold(), reading.triggered()).setConsistencyLevel(LOCAL_QUORUM)
                .setSerialConsistencyLevel(LOCAL_SERIAL)).wasApplied();
    }

    List<Reading> between(long id, Instant start, Instant end) {
        require(start.isBefore(end) && Duration.between(start, end).compareTo(Duration.ofDays(7)) <= 0,
                "Выберите период до семи суток");
        List<Reading> result = new ArrayList<>();
        for (LocalDate date = day(end.minusMillis(1)); !date.isBefore(day(start)); date = date.minusDays(1)) {
            for (Row row : session.execute(range.bind(id, date, start, end).setConsistencyLevel(LOCAL_QUORUM))) {
                require(result.size() < 1000, "Более 1000 строк, сократите период");
                result.add(read(row));
            }
        }
        return result;
    }
}
