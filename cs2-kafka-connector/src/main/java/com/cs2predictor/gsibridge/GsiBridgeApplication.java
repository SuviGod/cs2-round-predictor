package com.cs2predictor.gsibridge;

import com.cs2predictor.gsibridge.config.BridgeConfig;
import com.cs2predictor.gsibridge.config.ConfigLoader;
import com.cs2predictor.gsibridge.http.GsiHttpServer;
import com.cs2predictor.gsibridge.kafka.GsiEventProducer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GsiBridgeApplication {

    private static final Logger log = LoggerFactory.getLogger(GsiBridgeApplication.class);

    public static void main(String[] args) throws Exception {
        BridgeConfig config = ConfigLoader.load();
        GsiEventProducer producer = new GsiEventProducer(config.kafka());
        GsiHttpServer server = new GsiHttpServer(config, producer);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutdown signal received, stopping bridge");
            server.stop();
        }, "shutdown-hook"));
        server.start();
        log.info("CS2 GSI bridge started");
    }
}
