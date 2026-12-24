package ru.monitor.reading;

import java.math.BigDecimal;
import java.time.Instant;

public record ReadingInput(long sensorId, Instant at, BigDecimal value) {}
