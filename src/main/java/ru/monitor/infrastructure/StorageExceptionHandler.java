package ru.monitor.infrastructure;

import com.datastax.oss.driver.api.core.DriverException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

@RestControllerAdvice
class StorageExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(StorageExceptionHandler.class);

    @ExceptionHandler(HttpClientErrorException.Conflict.class)
    public ResponseEntity<String> stale() {
        return ResponseEntity.status(CONFLICT).body("Обновите ревизию документа");
    }

    @ExceptionHandler({RestClientException.class, DataAccessException.class, DriverException.class})
    public ResponseEntity<String> unavailable(Exception exception) {
        log.warn("Storage operation failed", exception);
        return ResponseEntity.status(SERVICE_UNAVAILABLE).body("Хранилище недоступно. Повторите тот же запрос.");
    }
}
