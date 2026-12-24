package ru.monitor.reading;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReadingRepositoryTest {
    @Test void dayIsUtc() {
        assertEquals(LocalDate.of(2026,12,21),
                ReadingRepository.day(OffsetDateTime.parse("2026-12-22T00:00:00+07:00").toInstant()));
    }
}
