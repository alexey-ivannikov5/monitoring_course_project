package ru.monitor.reading;

import java.math.BigDecimal;
import java.time.Instant;

public record Reading(long sensorId, Instant at, BigDecimal value, String rev, String rule,
                      BigDecimal threshold, boolean triggered) {}
