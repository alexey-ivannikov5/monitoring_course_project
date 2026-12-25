package ru.monitor;

import com.datastax.oss.driver.api.core.CqlSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"COUCHDB_USER=test", "COUCHDB_PASSWORD=test"})
@AutoConfigureMockMvc
class MonitoringApiTest {
    @Autowired MockMvc api;
    @MockitoBean JdbcTemplate db;
    @MockitoBean CqlSession session;

    @Test
    void sensorAndConfigurationRoutes() throws Exception {
        api.perform(get("/sensors")).andExpect(status().isOk()).andExpect(content().json("[]"));
        api.perform(get("/configs/1")).andExpect(status().isNotFound());
        api.perform(put("/configs/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void readingAndIncidentRoutes() throws Exception {
        api.perform(post("/readings").contentType(MediaType.APPLICATION_JSON).content("""
                {"sensorId":1,"at":"2026-01-01T00:00:00Z","value":2}
                """)).andExpect(status().isNotFound());
        api.perform(get("/readings").param("sensorId", "1")
                        .param("from", "2026-01-02T00:00:00Z").param("to", "2026-01-01T00:00:00Z"))
                .andExpect(status().isBadRequest());
        api.perform(get("/incidents")).andExpect(status().isOk()).andExpect(content().json("[]"));
        api.perform(post("/incidents/1/resolve").contentType(MediaType.APPLICATION_JSON).content("""
                {"operatorId":5,"at":"2026-01-01T00:00:00Z"}
                """)).andExpect(status().isConflict());
    }

    @Test
    void storageFailureReachesSharedHandler() throws Exception {
        when(db.queryForList(anyString())).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("offline"));
        api.perform(get("/sensors")).andExpect(status().isServiceUnavailable())
                .andExpect(content().string("Хранилище недоступно. Повторите тот же запрос."));
    }
}
