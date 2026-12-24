package ru.monitor.validation;

import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

public final class InputValidation {
    private static final Instant END_EXCLUSIVE = Instant.parse("2100-01-01T00:00:00Z");
    private static final BigDecimal NUMERIC_LIMIT = new BigDecimal("100000000");

    private InputValidation() {}

    public static void require(boolean valid, String message) {
        if (!valid) {
            throw new ResponseStatusException(BAD_REQUEST, message);
        }
    }

    public static BigDecimal number(BigDecimal value) {
        require(value != null && value.stripTrailingZeros().scale() <= 4
                && value.abs().compareTo(NUMERIC_LIMIT) < 0, "Ожидается NUMERIC(12,4)");
        return value;
    }

    public static void validateTime(Instant at) {
        require(at != null && at.getNano() % 1_000_000 == 0
                && !at.isBefore(Instant.EPOCH) && at.isBefore(END_EXCLUSIVE),
                "Требуется время с точностью до мс в 1970–2099 гг.");
    }
}
