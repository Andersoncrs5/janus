package org.janus.modules.activity.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.activity.RequestSamples;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.modules.activity.domain.request.RequestRecordFilter;
import org.janus.modules.activity.domain.request.RequestRecordFilter.RequestRecordFilterBuilder;
import org.janus.modules.activity.port.out.RequestLogRepository;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.filter.TextMatch;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.util.Comparator.comparing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.activity.RequestSamples.NOW;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("RequestLogRepositoryJdbc")
class RequestLogRepositoryJdbcTest extends BaseTest {

    @Inject
    RequestLogRepository repository;

    @Inject
    RequestLogRepositoryJdbc rows;

    private final Actor somebody = new Actor(Actor.Type.API_KEY, UUID.randomUUID(), UUID.randomUUID());

    private List<RequestRecord> find(UnaryOperator<RequestRecordFilterBuilder> filter) {
        return repository.find(filter.apply(RequestRecordFilter.builder().actorId(somebody.id())).build(), null, 10);
    }

    @Test
    @DisplayName("keeps everything about a request")
    void insertsAndReads() {
        RequestRecord full = RequestSamples.request().actor(somebody).build();
        RequestRecord other = RequestSamples.request().actor(somebody).route(null).client(null).traceId(null).build();

        repository.insertAll(List.of(full, other));

        assertThat(find(filter -> filter))
                .usingRecursiveFieldByFieldElementComparatorIgnoringFields("id").containsExactly(other, full)
                .isSortedAccordingTo(comparing(RequestRecord::id).reversed());
    }

    private static Arguments by(String name, UnaryOperator<RequestRecordFilterBuilder> filter, boolean isFound) {
        return argumentSet(name, filter, isFound);
    }

    static Stream<Arguments> filters() {
        return Stream.of(
                by("nothing", it -> it, true),
                by("method", it -> it.method("POST"), true),
                by("another method", it -> it.method("GET"), false),
                by("path", it -> it.path("/v1/role/7"), true),
                by("how the path starts", it -> it.path("/v1/").pathMatch(TextMatch.STARTS_WITH), true),
                by("half a path", it -> it.path("/v1"), false),
                by("status", it -> it.minStatus(400).maxStatus(499), true),
                by("another status", it -> it.minStatus(500).maxStatus(599), false),
                by("address", it -> it.ipAddress("203.0.113.9"), true),
                by("another address", it -> it.ipAddress("203.0.113.8"), false),
                by("trace", it -> it.traceId("0af7651916cd43dd8448eb211c80319c"), true),
                by("another trace", it -> it.traceId("1"), false),
                by("another credential", it -> it.credentialId(UUID.randomUUID()), false),
                by("time", it -> it.from(NOW).to(NOW.plusSeconds(1)), true),
                by("another time", it -> it.from(NOW.plusSeconds(1)), false));
    }

    @ParameterizedTest
    @MethodSource("filters")
    @DisplayName("finds the requests by")
    void finds(UnaryOperator<RequestRecordFilterBuilder> filter, boolean isFound) {
        repository.insertAll(List.of(RequestSamples.request().method("POST").status(404).actor(somebody).build()));

        assertThat(find(filter)).hasSize(isFound ? 1 : 0);
    }

    @Test
    @DisplayName("goes on after the last one that somebody saw")
    void pages() {
        repository.insertAll(IntStream.range(0, 3)
                .mapToObj(i -> RequestSamples.request().actor(somebody).millis(i).build()).toList());
        long newest = find(filter -> filter).getFirst().id();

        assertThat(repository.find(RequestRecordFilter.builder().actorId(somebody.id()).build(), newest, 1))
                .extracting(RequestRecord::millis).containsExactly(1);
    }

    @Test
    @DisplayName("lets the old ones go after half a year")
    void forgets() {
        assertThat(rows.oldRows()).isEqualTo(new OldRows("request_records", "occurred_at", Duration.ofDays(185)));
    }
}
