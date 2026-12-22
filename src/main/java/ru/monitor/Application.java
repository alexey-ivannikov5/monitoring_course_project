package ru.monitor;

import com.datastax.oss.driver.api.core.CqlSession;
import java.net.InetSocketAddress;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@SpringBootApplication
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

    @Bean
    CqlSession session(@Value("${CASS_HOST:cass1}") String host) {
        return CqlSession.builder().addContactPoint(new InetSocketAddress(host, 9042))
            .withLocalDatacenter("dc1").withKeyspace("monitoring").build();
    }

    @Bean
    RestClient couch(@Value("${COUCH_URL:http://couch1.local:5984}") String url) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(url).requestFactory(factory)
            .defaultHeaders(h -> h.setBasicAuth("admin","monitoring-demo")).build();
    }
}
