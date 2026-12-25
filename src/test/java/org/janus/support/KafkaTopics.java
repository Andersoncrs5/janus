package org.janus.support;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.janus.support.contract.EventDocument;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Reads the topics as another system does.
 */
public final class KafkaTopics {

    private KafkaTopics() {
    }

    /**
     * Waits for the first messages about a subject, however old they are, and compares them with the contract.
     */
    public static List<ConsumerRecord<String, String>> recordsAbout(
            String servers, String topic, String subject, int count) {
        Map<String, Object> settings = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, servers,
                ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        List<ConsumerRecord<String, String>> found = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer =
                     new KafkaConsumer<>(settings, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(topic));
            await().atMost(Duration.ofSeconds(20)).until(() -> {
                consumer.poll(Duration.ofMillis(200)).forEach(record -> {
                    if (subject.equals(record.key())) {
                        found.add(record);
                    }
                });
                return found.size() >= count;
            });
        }
        EventDocument contract = EventDocument.read();
        assertThat(found.stream().map(ConsumerRecord::value).filter(contract::hasTypeOf)
                .flatMap(message -> contract.differencesOf(message).stream()))
                .as("differences between the messages and asyncapi.yaml").isEmpty();
        return found;
    }
}
