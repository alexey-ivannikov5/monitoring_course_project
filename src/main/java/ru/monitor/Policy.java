package ru.monitor;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import org.springframework.web.server.ResponseStatusException;

record Policy(String type, BigDecimal min, BigDecimal max, BigDecimal trigger) {
    record Decision(String rule, BigDecimal threshold, boolean triggered) {}

    static void require(boolean valid, String message) {
        if (!valid) throw new ResponseStatusException(BAD_REQUEST, message);
    }

    static BigDecimal number(BigDecimal value) {
        require(value != null && value.stripTrailingZeros().scale() <= 4
                && value.abs().compareTo(new BigDecimal("100000000")) < 0, "Ожидается NUMERIC(12,4)");
        return value;
    }

    private static BigDecimal field(JsonNode object, String key) {
        if (!object.has(key)) return null;
        require(object.get(key).isNumber(), "Невалидное поле " + key);
        return number(object.get(key).decimalValue());
    }

    static Policy parse(String type, JsonNode doc) {
        require(doc != null && type.equals(doc.path("type").asText()), "Тип датчика не совпадает");
        var interval = doc.path("intervalSeconds");
        require(interval.isIntegralNumber() && interval.canConvertToInt() && interval.intValue()>0,
                "Неверный интервал");
        var limits = doc.path("limits");
        var low = field(limits,"min");
        var high = field(limits,"max");
        var trigger = field(doc.path("alarm"),"triggerValue");
        if (type.equals("temperature") || type.equals("humidity")) {
            require(!doc.has("alarm") && (low != null || high != null), "Нужна граница диапазона");
            require(low == null || high == null || low.compareTo(high)<0, "min должен быть меньше max");
        } else {
            require(!doc.has("limits") && trigger != null && binary(trigger), "Ожидается сигнал 0 или 1");
        }
        return new Policy(type, low, high, trigger);
    }

    private static boolean binary(BigDecimal v) {
        return v.signum() == 0 || v.compareTo(BigDecimal.ONE) == 0;
    }

    Decision apply(BigDecimal value) {
        number(value);
        if (trigger != null) {
            require(binary(value), "Допустимы только 0 и 1");
            return new Decision("EQUAL", trigger, value.compareTo(trigger) == 0);
        }
        if (type.equals("humidity"))
            require(value.signum() >= 0 && value.compareTo(BigDecimal.valueOf(100)) <= 0, "Влажность вне 0–100%");
        if (min != null && value.compareTo(min) < 0) return new Decision("BELOW", min, true);
        if (max != null && value.compareTo(max) > 0) return new Decision("ABOVE", max, true);
        return new Decision("NORMAL", null, false);
    }
}
