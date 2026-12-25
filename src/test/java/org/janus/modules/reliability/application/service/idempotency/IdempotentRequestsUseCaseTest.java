package org.janus.modules.reliability.application.service.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.janus.modules.reliability.domain.idempotency.Idempotency;
import org.janus.modules.reliability.domain.idempotency.IdempotencyRecord;
import org.janus.modules.reliability.domain.idempotency.IdempotentRequest;
import org.janus.modules.reliability.domain.idempotency.StoredResponse;
import org.janus.modules.reliability.port.out.IdempotencyKeyRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretCipherPort;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.properties.IdempotencyProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("IdempotentRequestsUseCase")
class IdempotentRequestsUseCaseTest {

    private static final UUID KEY = UUID.randomUUID();
    private static final UUID RESERVATION = UUID.randomUUID();
    private static final StoredResponse RESPONSE = new StoredResponse(201, "application/json", "{\"id\":1}");
    private static final IdempotentRequest REQUEST = new IdempotentRequest("user", KEY, "fingerprint");

    @Mock
    IdempotencyKeyRepository repository;

    @Mock
    SecretCipherPort cipher;

    @Captor
    ArgumentCaptor<String> content;

    TestClock clock = new TestClock();
    IdempotentRequestsUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new IdempotentRequestsUseCase(
                repository, cipher, new JsonCodec(new ObjectMapper()),
                ConfigMappings.of(IdempotencyProperties.class, Map.of()), clock);
        lenient().when(cipher.encrypt(any(), any())).then(call -> "encrypted " + call.getArgument(0));
        lenient().when(cipher.decrypt(any(), any()))
                .then(call -> call.<String>getArgument(0).substring("encrypted ".length()));
    }

    @Test
    @DisplayName("lets the first request go on, for a minute, and stores encrypted what recognizes it")
    void firstRequest() {
        when(repository.reserve(new IdempotentRequest("user", KEY, "encrypted fingerprint"), clock.now().plusMinutes(1)))
                .thenReturn(Optional.of(RESERVATION));

        Result<Idempotency> result = useCase.begin(REQUEST);

        assertThat(result.getData()).isEqualTo(new Idempotency.First(RESERVATION));
        verify(cipher).encrypt("fingerprint", "idempotency:" + KEY);
        verify(repository, never()).find(any());
    }

    @Test
    @DisplayName("stores the answer encrypted for a day, bound to its key, and gives it back")
    void replays() {
        useCase.complete(REQUEST, RESERVATION, RESPONSE);

        verify(cipher).encrypt(content.capture(), eq("idempotency:" + KEY));
        verify(repository).complete(RESERVATION, "encrypted " + content.getValue(), clock.now().plusDays(1));

        when(repository.reserve(any(), any())).thenReturn(Optional.empty());
        when(repository.find(REQUEST)).thenReturn(Optional.of(
                new IdempotencyRecord("encrypted fingerprint", "encrypted " + content.getValue())));
        assertThat(useCase.begin(REQUEST).getData()).isEqualTo(new Idempotency.Repeated(RESPONSE));
        verify(cipher).decrypt("encrypted " + content.getValue(), "idempotency:" + KEY);
    }

    @Test
    @DisplayName("refuses the key of another request, even while that one is running")
    void otherRequest() {
        when(repository.reserve(any(), any())).thenReturn(Optional.empty());
        when(repository.find(REQUEST)).thenReturn(Optional.of(new IdempotencyRecord("encrypted another", null)));

        Result<Idempotency> result = useCase.begin(REQUEST);

        assertThat(result.getStatus()).isEqualTo(422);
        assertThat(result.getCode()).isEqualTo("idempotency_key_reused");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("asks who repeats a request to wait while the first is running, or has just ended")
    void stillRunning(boolean exists) {
        when(repository.reserve(any(), any())).thenReturn(Optional.empty());
        when(repository.find(REQUEST))
                .thenReturn(exists ? Optional.of(new IdempotencyRecord("encrypted fingerprint", null)) : Optional.empty());

        Result<Idempotency> result = useCase.begin(REQUEST);

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getError()).isEqualTo("The first request with this Idempotency-Key is still running");
        assertThat(result.getCode()).isEqualTo("idempotency_key_in_use");
    }

    @Test
    @DisplayName("frees the key when the request failed")
    void abandons() {
        useCase.abandon(RESERVATION);

        verify(repository).delete(RESERVATION);
        verifyNoMoreInteractions(repository);
    }
}
