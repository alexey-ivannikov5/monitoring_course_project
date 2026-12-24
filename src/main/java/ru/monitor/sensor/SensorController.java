package ru.monitor.sensor;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SensorController {
    private final SensorRepository sensors;

    SensorController(SensorRepository sensors) {
        this.sensors = sensors;
    }

    @GetMapping("/sensors")
    public List<Map<String, Object>> sensors() {
        return sensors.findAll();
    }
}
