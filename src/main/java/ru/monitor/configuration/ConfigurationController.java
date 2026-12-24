package ru.monitor.configuration;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/configs/{id}")
public class ConfigurationController {
    private final ConfigurationService configurations;

    ConfigurationController(ConfigurationService configurations) {
        this.configurations = configurations;
    }

    @GetMapping
    public ObjectNode config(@PathVariable long id) {
        return configurations.find(id);
    }

    @PutMapping
    public ObjectNode change(@PathVariable long id, @RequestBody ObjectNode document) {
        return configurations.update(id, document);
    }
}
