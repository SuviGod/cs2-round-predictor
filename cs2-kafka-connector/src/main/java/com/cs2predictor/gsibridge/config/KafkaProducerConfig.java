package com.cs2predictor.gsibridge.config;

public record KafkaProducerConfig(
        String bootstrapServers,
        String topic,
        String acks,
        int lingerMs,
        String compressionType,
        String securityProtocol,
        String saslMechanism,
        String saslUsername,
        String saslPassword
) {}
