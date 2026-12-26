package org.janus.modules.reliability.adapter;

import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.reactive.messaging.kafka.KafkaClientService;
import jakarta.inject.Inject;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.ConsumerGroupDescription;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.CooperativeStickyAssignor;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;

import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Kafka says nothing about a setting that nobody reads.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("Kafka really gets the settings")
class KafkaSettingsTest {

    @Inject
    KafkaClientService kafka;

    @ConfigProperty(name = "kafka.bootstrap.servers")
    String servers;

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
                .containsEntry(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false")
                .containsEntry(ConsumerConfig.PARTITION_ASSIGNMENT_STRATEGY_CONFIG,
                        CooperativeStickyAssignor.class.getName());
    }

    @Test
    @DisplayName("of the topics where commands wait, and of the one where they end")
    void retries() {
        try (Admin admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, servers))) {
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(groups(admin))
                    .containsEntry("janus", Set.of("janus.commands"))
                    .containsEntry("janus-retries", Set.of("janus.commands.retry_200", "janus.commands.retry_400")));
        }
    }

    /**
     * @return the topics of each group
     */
    private static Map<String, Set<String>> groups(Admin admin) throws ExecutionException, InterruptedException {
        return admin.describeConsumerGroups(List.of("janus", "janus-retries")).all().get().values().stream()
                .collect(toMap(ConsumerGroupDescription::groupId, group -> group.members().stream()
                        .flatMap(member -> member.assignment().topicPartitions().stream())
                        .map(TopicPartition::topic)
                        .collect(toSet())));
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
