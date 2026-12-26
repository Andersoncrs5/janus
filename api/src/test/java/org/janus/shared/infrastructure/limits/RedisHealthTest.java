package org.janus.shared.infrastructure.limits;

import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponse.Status;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.microprofile.health.HealthCheckResponse.Status.DOWN;
import static org.eclipse.microprofile.health.HealthCheckResponse.Status.UP;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@Tag("unit")
@DisplayName("The health of Redis")
@ExtendWith(MockitoExtension.class)
class RedisHealthTest {

    @Mock
    RequestCounter counter;

    static Stream<Arguments> states() {
        return Stream.of(
                argumentSet("there is none", false, false, UP, "Each instance counts requests for itself"),
                argumentSet("it answers", true, true, UP, "Counts requests for all instances together"),
                argumentSet("it does not answer", true, false, DOWN, "Each instance counts requests for itself"));
    }

    @ParameterizedTest
    @MethodSource("states")
    @DisplayName("is known when ")
    void states(boolean shared, boolean answers, Status status, String state) {
        when(counter.isShared()).thenReturn(shared);
        lenient().when(counter.reachesRedis()).thenReturn(answers);

        assertThat(new RedisHealth(counter).call())
                .returns("Redis", HealthCheckResponse::getName)
                .returns(status, HealthCheckResponse::getStatus)
                .returns(Optional.of(Map.of("state", state)), HealthCheckResponse::getData);
    }
}
