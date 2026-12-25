package org.janus.modules.reliability.adapter;

import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.reactive.messaging.kafka.KafkaClientService;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kafka says nothing about a setting that nobody reads.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("Kafka really gets the settings")
class KafkaSettingsTest {

    @Inject
    KafkaClientService kafka;

    private static Map<String, String> texts(Map<String, ?> settings) {
        Map<String, String> texts = new HashMap<>();
        settings.forEach((name, value) -> texts.put(name, String.valueOf(value)));
        return texts;
    }

    @Test
    @DisplayName("of the commands")
    void commands() {
        assertThat(texts(kafka.getConsumer("commands").configuration()))
                .containsEntry(ConsumerConfig.GROUP_ID_CONFIG, "janus")
                .containsEntry(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest")
                .containsEntry(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");
    }

    @Test
    @DisplayName("of the events")
    void events() {
        assertThat(texts(kafka.getProducer("events").configuration()))
                .containsEntry(ProducerConfig.ACKS_CONFIG, "all")
                .containsEntry(ProducerConfig.MAX_BLOCK_MS_CONFIG, "5000")
                .containsEntry(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, "10000")
                .containsEntry(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, "20000");
    }
}
