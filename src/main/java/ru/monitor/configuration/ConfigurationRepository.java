package ru.monitor.configuration;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Repository;
import org.springframework.web.client.RestClient;

@Repository
public class ConfigurationRepository {
    private final RestClient couch;

    ConfigurationRepository(RestClient couch) {
        this.couch = couch;
    }

    public ObjectNode find(long id) {
        return couch.get().uri("/configs/sensor:{id}", id).retrieve().body(ObjectNode.class);
    }

    ObjectNode update(long id, ObjectNode document) {
        return couch.put().uri("/configs/sensor:{id}", id).contentType(MediaType.APPLICATION_JSON)
                .body(document).retrieve().body(ObjectNode.class);
    }
}
