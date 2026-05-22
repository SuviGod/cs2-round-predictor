package com.cs2predictor.gsibridge.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.nio.file.Path;

public class ConfigLoader {

    private static final String DEFAULT_PATH = "config/bridge-config.yaml";

    public static BridgeConfig load() throws Exception {
        String path = System.getProperty("bridge.config", DEFAULT_PATH);
        ObjectMapper mapper = new ObjectMapper(new YAMLFactory());
        return mapper.readValue(Path.of(path).toFile(), BridgeConfig.class);
    }
}
