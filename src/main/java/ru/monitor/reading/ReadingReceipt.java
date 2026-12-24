package ru.monitor.reading;

public record ReadingReceipt(Reading reading, boolean repeated, Long newIncidentId) {}
