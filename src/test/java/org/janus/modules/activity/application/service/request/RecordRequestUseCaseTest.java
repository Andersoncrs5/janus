package org.janus.modules.activity.application.service.request;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.janus.modules.activity.RequestSamples;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.shared.infrastructure.properties.RequestLogProperties;
import org.janus.support.CapturedLog;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("RecordRequestUseCase")
class RecordRequestUseCaseTest {

    private final RequestBuffer buffer = new RequestBuffer(new SimpleMeterRegistry());

    private RecordRequestUseCase useCase(String... settings) {
        Map<String, String> properties = new HashMap<>();
        for (int i = 0; i < settings.length; i += 2) {
            properties.put("janus.request-log." + settings[i], settings[i + 1]);
        }
        return new RecordRequestUseCase(ConfigMappings.of(RequestLogProperties.class, properties), buffer);
    }

    private static List<String> linesOf(Runnable work) {
        try (CapturedLog log = new CapturedLog(RecordRequestUseCase.class)) {
            work.run();
            return log.lines();
        }
    }

    @Test
    @DisplayName("says in the log what somebody asked for, and what became of it, and keeps it for the database")
    void tells() {
        RequestRecord request = RequestSamples.request().build();

        assertThat(linesOf(() -> useCase().execute(request)))
                .containsExactly("INFO GET /v1/role/7 200 in 12 ms, from 203.0.113.9");
        assertThat(buffer.take()).containsExactly(request);
    }

    @Test
    @DisplayName("does only one of both when somebody wants that")
    void one() {
        RequestRecord request = RequestSamples.request().build();

        assertThat(linesOf(() -> useCase("lines", "false").execute(request))).isEmpty();
        assertThat(buffer.take()).containsExactly(request);

        assertThat(linesOf(() -> useCase("save", "false").execute(request))).hasSize(1);
        assertThat(buffer.take()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"/q/openapi, true", "/.well-known/jwks.json, true",
            "/v1/role, false", "/login, false", "/quiet, false"})
    @DisplayName("leaves out what machines ask for all day")
    void skips(String path, boolean isSkipped) {
        useCase().execute(RequestSamples.request().path(path).build());

        assertThat(buffer.take()).hasSize(isSkipped ? 0 : 1);
    }

    @Test
    @DisplayName("leaves out what the operator does not want to see")
    void skipsOther() {
        RecordRequestUseCase useCase = useCase("skip", "/v1/access/,/oauth2/introspect");

        Stream.of("/v1/access/check", "/oauth2/introspect", "/oauth2/token", "/q/health")
                .forEach(path -> useCase.execute(RequestSamples.request().path(path).build()));

        assertThat(buffer.take()).extracting(RequestRecord::path).containsExactly("/oauth2/token", "/q/health");
    }
}
