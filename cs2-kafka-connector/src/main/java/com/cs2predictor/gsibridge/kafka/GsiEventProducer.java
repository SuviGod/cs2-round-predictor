package com.cs2predictor.gsibridge.kafka;

import com.cs2predictor.gsibridge.config.KafkaProducerConfig;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.apache.kafka.common.config.SaslConfigs;
import org.apache.kafka.common.config.SslConfigs;

import java.util.Properties;

public class GsiEventProducer implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(GsiEventProducer.class);

    private final KafkaProducer<String, String> producer;
    private final String topic;

    public GsiEventProducer(KafkaProducerConfig config) {
        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, config.bootstrapServers());
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.ACKS_CONFIG, config.acks());
        props.put(ProducerConfig.LINGER_MS_CONFIG, config.lingerMs());
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, config.compressionType());
        if (config.securityProtocol() != null && !config.securityProtocol().isBlank()) {
            props.put("security.protocol", config.securityProtocol());
            props.put(SaslConfigs.SASL_MECHANISM, config.saslMechanism());
            props.put(SaslConfigs.SASL_JAAS_CONFIG,
                    "org.apache.kafka.common.security.scram.ScramLoginModule required " +
                    "username=\"" + config.saslUsername() + "\" " +
                    "password=\"" + config.saslPassword() + "\";");
        }
        this.producer = new KafkaProducer<>(props);
        this.topic = config.topic();
        log.info("Kafka producer ready, bootstrap={}, topic={}", config.bootstrapServers(), config.topic());
    }

    /**
     * Asynchronously publishes a GSI event. The callback logs any broker-side error.
     * Throws only on serialization failure (synchronous), which the caller maps to HTTP 500.
     *
     * @param steamId provider.steamid — Kafka partition key
     * @param json    raw GSI JSON body, forwarded unchanged
     */
    public void send(String steamId, String json) {
        producer.send(new ProducerRecord<>(topic, steamId, json), (metadata, ex) -> {
            if (ex != null) {
                log.error("Kafka send failed, key={}: {}", steamId, ex.getMessage());
            } else {
                log.debug("Published to {}:{}, offset={}", metadata.topic(), metadata.partition(), metadata.offset());
            }
        });
    }

    @Override
    public void close() {
        producer.flush();
        producer.close();
        log.info("Kafka producer closed");
    }
}
