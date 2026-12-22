package ru.monitor;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.web.server.ResponseStatusException;

class PolicyTest {
    private final Policy temperature = new Policy("temperature",null,BigDecimal.valueOf(35),null);

    @Test void strictLimit() {
        assertFalse(temperature.apply(BigDecimal.valueOf(35)).triggered());
        assertTrue(temperature.apply(new BigDecimal("35.0001")).triggered());
    }
    @Test void binaryInput() {
        var policy=new Policy("water_leak",null,null,BigDecimal.ONE);
        assertThrows(ResponseStatusException.class,()->policy.apply(BigDecimal.TEN));
        assertTrue(policy.apply(new BigDecimal("1.0")).triggered());
        assertFalse(policy.apply(BigDecimal.ZERO).triggered());
    }
    @Test void badInterval() throws Exception {
        var doc=new ObjectMapper().readTree("""
          {"type":"humidity","intervalSeconds":10,"limits":{"min":50,"max":20}}
          """);
        assertThrows(ResponseStatusException.class,()->Policy.parse("humidity",doc));
    }
    @Test void dayIsUtc() {
        assertEquals(LocalDate.of(2026,12,21),
                History.day(OffsetDateTime.parse("2026-12-22T00:00:00+07:00").toInstant()));
    }
    @Test void noSilentRounding() {
        assertThrows(ResponseStatusException.class,()->temperature.apply(new BigDecimal("35.00001")));
    }
}
