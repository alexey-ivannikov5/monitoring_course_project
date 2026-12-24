package ru.monitor.reading;

import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/readings")
public class ReadingController {
    private final ReadingService readings;

    ReadingController(ReadingService readings) {
        this.readings = readings;
    }

    @PostMapping
    public ReadingReceipt accept(@RequestBody ReadingInput input) {
        return readings.accept(input);
    }

    @GetMapping
    public List<Reading> history(@RequestParam long sensorId, @RequestParam Instant from, @RequestParam Instant to) {
        return readings.between(sensorId, from, to);
    }
}
