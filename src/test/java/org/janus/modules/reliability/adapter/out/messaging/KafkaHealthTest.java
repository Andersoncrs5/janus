package org.janus.modules.reliability.adapter.out.messaging;

import io.quarkus.kafka.client.runtime.KafkaAdminClient;
import jakarta.enterprise.inject.Instance;
import org.apache.kafka.clients.admin.DescribeClusterResult;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.Node;
import org.apache.kafka.common.config.ConfigException;
import org.apache.kafka.common.errors.DisconnectException;
import org.apache.kafka.common.internals.KafkaFutureImpl;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponse.Status;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@Tag("unit")
@DisplayName("The health of Kafka")
@ExtendWith(MockitoExtension.class)
class KafkaHealthTest {

    private static final String WAITS = "Does not answer. The messages wait in the database";

    @Mock
    Instance<KafkaAdminClient> kafka;

    @Mock
    KafkaAdminClient admin;

    @Mock
    DescribeClusterResult cluster;

    private static HealthCheckResponse whenUsed(Instance<KafkaAdminClient> kafka) {
        return new KafkaHealth(kafka, true).call();
    }

    @Test
    @DisplayName("says how many brokers there are")
    void answers() {
        when(kafka.get()).thenReturn(admin);
        when(admin.getCluster()).thenReturn(cluster);
        when(cluster.nodes()).thenReturn(KafkaFuture.completedFuture(List.of(new Node(1, "a", 9092), new Node(2, "b", 9092))));

        assertThat(whenUsed(kafka))
                .returns("Kafka", HealthCheckResponse::getName)
                .returns(Status.UP, HealthCheckResponse::getStatus)
                .returns(Optional.of(Map.of("state", "Carries the messages", "brokers", 2L)), HealthCheckResponse::getData);
    }

    static Stream<KafkaFuture<Collection<Node>>> problems() {
        KafkaFutureImpl<Collection<Node>> broken = new KafkaFutureImpl<>();
        broken.completeExceptionally(new DisconnectException());
        return Stream.of(new KafkaFutureImpl<>(), broken);
    }

    @ParameterizedTest
    @MethodSource("problems")
    @DisplayName("is bad when the brokers do not answer, or only with an error, and the messages are safe then")
    void doesNotAnswer(KafkaFuture<Collection<Node>> answer) {
        when(kafka.get()).thenReturn(admin);
        when(admin.getCluster()).thenReturn(cluster);
        when(cluster.nodes()).thenReturn(answer);

        assertThat(whenUsed(kafka))
                .returns(Status.DOWN, HealthCheckResponse::getStatus)
                .returns(Optional.of(Map.of("state", WAITS)), HealthCheckResponse::getData);
    }

    @Test
    @DisplayName("is bad when nobody even knows the address of the brokers")
    void noAddress() {
        when(kafka.get()).thenThrow(new ConfigException("No resolvable bootstrap urls"));

        assertThat(whenUsed(kafka)).returns(Status.DOWN, HealthCheckResponse::getStatus);
    }

    @Test
    @DisplayName("lets who has to stop do so")
    void interrupted() {
        when(kafka.get()).thenReturn(admin);
        when(admin.getCluster()).thenReturn(cluster);
        when(cluster.nodes()).thenReturn(new KafkaFutureImpl<>());
        Thread.currentThread().interrupt();

        assertThat(whenUsed(kafka)).returns(Status.DOWN, HealthCheckResponse::getStatus);

        assertThat(Thread.interrupted()).isTrue();
    }

    @Test
    @DisplayName("is good without Kafka when nobody wants messages, and nobody looks for it then")
    void notUsed() {
        assertThat(new KafkaHealth(kafka, false).call())
                .returns(Status.UP, HealthCheckResponse::getStatus)
                .returns(Optional.of(Map.of("state", "Not used")), HealthCheckResponse::getData);

        verifyNoInteractions(kafka);
    }
}
