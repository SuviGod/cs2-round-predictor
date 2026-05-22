package com.cs2predictor.gsibridge.http;

import com.cs2predictor.gsibridge.config.BridgeConfig;
import com.cs2predictor.gsibridge.filter.GsiEventFilter;
import com.cs2predictor.gsibridge.kafka.GsiEventProducer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GsiHttpServer {

    private static final Logger log = LoggerFactory.getLogger(GsiHttpServer.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final BridgeConfig config;
    private final GsiEventProducer producer;
    private Javalin app;

    public GsiHttpServer(BridgeConfig config, GsiEventProducer producer) {
        this.config = config;
        this.producer = producer;
    }

    Javalin buildApp() {
        String path = config.server().endpointPath();
        return Javalin.create()
                .events(e -> e.serverStopped(() -> {
                    producer.close();
                    log.info("GSI bridge stopped");
                }))
                .post(path, ctx -> {
                    String body = ctx.body();
                    log.info("GSI POST from {} ({} bytes)", ctx.ip(), body.length());
                    log.debug("payload:\n{}", body);

                    JsonNode root;
                    try {
                        root = MAPPER.readTree(body);
                    } catch (Exception e) {
                        log.warn("Unparseable JSON from {}: {}", ctx.ip(), e.getMessage());
                        ctx.status(400);
                        return;
                    }

                    if (config.server().authEnabled()) {
                        String token = root.path("auth").path("token").asText(null);
                        if (!config.server().authToken().equals(token)) {
                            log.warn("Rejected request from {} — invalid auth token", ctx.ip());
                            ctx.status(403);
                            return;
                        }
                    }

                    if (!GsiEventFilter.isActionable(root, config.server().requireCompetitiveMode())) {
                        log.debug("Dropping non-actionable event from {}", ctx.ip());
                        ctx.status(204);
                        return;
                    }

                    String steamId = root.path("provider").path("steamid").asText(null);
                    log.debug("actionable event, forwarding to Kafka: steamId={}", steamId);
                    try {
                        producer.send(steamId, body);
                    } catch (Exception e) {
                        log.error("Kafka send failed for steamid={}: {}", steamId, e.getMessage());
                        ctx.status(500);
                        return;
                    }
                    ctx.status(204);
                });
    }

    public void start() {
        if (!config.server().authEnabled()) {
            log.warn("*** AUTH DISABLED — all requests are accepted without token validation ***");
        }
        app = buildApp().start(config.server().port());
        log.info("GSI bridge listening on :{}{}", app.port(), config.server().endpointPath());
    }

    public int getPort() {
        return app.port();
    }

    public void stop() {
        if (app != null) app.stop();
    }
}
