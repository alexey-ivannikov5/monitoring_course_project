package ru.monitor.reading;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.monitor.configuration.ConfigurationRepository;
import ru.monitor.configuration.Policy;
import ru.monitor.incident.IncidentRepository;
import ru.monitor.sensor.SensorRepository;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
import static ru.monitor.validation.InputValidation.number;
import static ru.monitor.validation.InputValidation.validateTime;

@Service
class ReadingService {
    private final ReadingRepository history;
    private final SensorRepository sensors;
    private final ConfigurationRepository configurations;
    private final IncidentRepository incidents;

    ReadingService(ReadingRepository history, SensorRepository sensors,
                   ConfigurationRepository configurations, IncidentRepository incidents) {
        this.history = history;
        this.sensors = sensors;
        this.configurations = configurations;
        this.incidents = incidents;
    }

    ReadingReceipt accept(ReadingInput input) {
        long id = input.sensorId();
        Instant time = input.at();
        validateTime(time);
        number(input.value());
        String type = sensors.activeType(id);
        Reading reading = history.get(id, time);
        boolean repeated = reading != null;
        if (reading == null) {
            var document = configurations.find(id);
            var decision = Policy.parse(type, document).apply(input.value());
            reading = new Reading(id, time, input.value(), document.get("_rev").asText(),
                    decision.rule(), decision.threshold(), decision.triggered());
            if (!history.save(reading)) {
                repeated = true;
                reading = history.get(id, time);
                if (reading == null) {
                    throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Повторите запрос");
                }
            }
        }
        if (reading.value().compareTo(input.value()) != 0) {
            throw new ResponseStatusException(CONFLICT, "В эту миллисекунду уже записано другое значение");
        }
        Long incident = reading.triggered() ? incidents.register(reading) : null;
        return new ReadingReceipt(reading, repeated, incident);
    }

    List<Reading> between(long sensorId, Instant from, Instant to) {
        validateTime(from);
        validateTime(to);
        return history.between(sensorId, from, to);
    }
}
