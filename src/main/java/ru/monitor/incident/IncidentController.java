package ru.monitor.incident;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.CONFLICT;
import static ru.monitor.validation.InputValidation.validateTime;

@RestController
@RequestMapping("/incidents")
public class IncidentController {
    public record Close(long operatorId, Instant at) {}

    private final IncidentRepository incidents;

    IncidentController(IncidentRepository incidents) {
        this.incidents = incidents;
    }

    @GetMapping
    public List<Map<String, Object>> incidents(@RequestParam(defaultValue = "false") boolean openOnly) {
        return incidents.findAll(openOnly);
    }

    @PostMapping("/{id}/resolve")
    public Map<String, Long> close(@PathVariable long id, @RequestBody Close body) {
        validateTime(body.at());
        if (!incidents.resolve(id, body.operatorId(), body.at())) {
            throw new ResponseStatusException(CONFLICT, "Проверьте оператора, инцидент и время закрытия");
        }
        return Map.of("resolved", id);
    }
}
