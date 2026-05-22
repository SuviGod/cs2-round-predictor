package com.cs2predictor.gsibridge.http;

import com.cs2predictor.gsibridge.config.BridgeConfig;
import com.cs2predictor.gsibridge.config.KafkaProducerConfig;
import com.cs2predictor.gsibridge.config.ServerConfig;
import com.cs2predictor.gsibridge.kafka.GsiEventProducer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GsiHttpServerTest {

    private static final String TOKEN = "test-secret";
    private static final BridgeConfig CONFIG = new BridgeConfig(
            new ServerConfig(0, "/gsi", TOKEN, true, true),
            new KafkaProducerConfig("localhost:9092", "cs2.gsi.events", "1", 5, "lz4")
    );

    // Warmup payload: passes auth (valid token), dropped by filter (not actionable) → never reaches Kafka
    private static final String WARMUP_PAYLOAD =
            "{\"auth\":{\"token\":\"" + TOKEN + "\"}," +
            "\"map\":{\"phase\":\"warmup\",\"mode\":\"competitive\"}," +
            "\"allplayers\":{\"1\":{}}}";

    private static GsiHttpServer server;
    private static HttpClient http;
    private static String baseUrl;

    @BeforeAll
    static void startServer() {
        var producer = new GsiEventProducer(CONFIG.kafka());
        server = new GsiHttpServer(CONFIG, producer);
        server.start();
        http = HttpClient.newHttpClient();
        baseUrl = "http://localhost:" + server.getPort() + "/gsi";
    }

    @AfterAll
    static void stopServer() {
        server.stop();
    }

    private HttpResponse<Void> post(String body) throws Exception {
        var request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.discarding());
    }

    @Test
    void validToken_returns204() throws Exception {
        assertEquals(204, post(WARMUP_PAYLOAD).statusCode());
    }

    @Test
    void invalidToken_returns403() throws Exception {
        assertEquals(403, post("{\"auth\":{\"token\":\"wrong\"}}").statusCode());
    }

    @Test
    void missingAuthField_returns403() throws Exception {
        assertEquals(403, post("{\"provider\":{\"steamid\":\"123\"}}").statusCode());
    }
}
