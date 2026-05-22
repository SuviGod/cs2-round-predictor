package com.cs2predictor.gsibridge.config;

public record ServerConfig(
        int port,
        String endpointPath,
        String authToken,
        boolean authEnabled,
        boolean requireCompetitiveMode
) {}
