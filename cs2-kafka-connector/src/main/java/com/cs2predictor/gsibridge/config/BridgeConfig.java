package com.cs2predictor.gsibridge.config;

public record BridgeConfig(ServerConfig server, KafkaProducerConfig kafka) {}
