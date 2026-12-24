package ru.monitor.configuration;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;
import ru.monitor.sensor.SensorRepository;

import static ru.monitor.validation.InputValidation.require;

@Service
class ConfigurationService {
    private final SensorRepository sensors;
    private final ConfigurationRepository documents;

    ConfigurationService(SensorRepository sensors, ConfigurationRepository documents) {
        this.sensors = sensors;
        this.documents = documents;
    }

    ObjectNode find(long id) {
        sensors.activeType(id);
        return documents.find(id);
    }

    ObjectNode update(long id, ObjectNode document) {
        Policy.parse(sensors.activeType(id), document);
        require(document.path("_id").asText().equals("sensor:" + id) && !document.path("_rev").asText().isBlank(),
                "Нужен исходный документ с _id и _rev");
        document.retain("_id", "_rev", "type", "intervalSeconds", "limits", "alarm");
        return documents.update(id, document);
    }
}
