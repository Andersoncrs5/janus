package org.janus.modules.apikey.application.service.key;

import jakarta.enterprise.event.Event;
import org.janus.modules.apikey.application.dto.key.ApiKeyDTO;
import org.janus.modules.apikey.application.dto.key.CreateApiKeyDTO;
import org.janus.modules.apikey.application.dto.key.NewApiKeyDTO;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.event.ApiKeyCreated;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.ApiKeyProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CreateApiKeyUseCase")
class CreateApiKeyUseCaseTest {

    private static final Caller CREATOR = Caller.builder()
            .type(Caller.Type.SESSION)
            .userId(UUID.randomUUID())
            .permissions(Set.of("users:read", "users:create"))
            .build();

    @Mock
    ApiKeyRepository repository;

    @Mock
    Event<DomainEvent> events;

    @Spy
    ApiKeyProperties properties = ConfigMappings.of(ApiKeyProperties.class, Map.of());

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    CreateApiKeyUseCase useCase;

    @Captor
    ArgumentCaptor<ApiKeyEntity> stored;

    private static CreateApiKeyDTO dto(OffsetDateTime expiresAt, String... permissions) {
        return new CreateApiKeyDTO(" Payroll ", Set.of(permissions), Set.of("203.0.113.0/24"), expiresAt);
    }

    private void storing() {
        when(repository.insert(any())).then(call -> {
            ApiKeyEntity key = call.getArgument(0);
            key.setId(UUID.randomUUID());
            return key;
        });
    }

    @Test
    @DisplayName("shows the key once, stores only its hash, and tells the others")
    void creates() {
        storing();

        Result<NewApiKeyDTO> result = useCase.execute(dto(null, "users:read"), CREATOR);

        InOrder order = inOrder(repository, events);
        order.verify(repository).insert(stored.capture());
        ApiKeyEntity key = stored.getValue();
        order.verify(events).fire(new ApiKeyCreated(CREATOR.userId(), key.getId()));
        ApiKeySecret secret = ApiKeySecret.parse(result.getData().key()).orElseThrow();
        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData().details()).isEqualTo(ApiKeyDTO.of(key));
        assertThat(key)
                .returns(CREATOR.userId(), ApiKeyEntity::getUserId)
                .returns("Payroll", ApiKeyEntity::getName)
                .returns(secret.start(), ApiKeyEntity::getStart)
                .returns(secret.hash(), ApiKeyEntity::getHash)
                .returns(Set.of("users:read"), ApiKeyEntity::getPermissions)
                .returns(Set.of("203.0.113.0/24"), ApiKeyEntity::getNetworks)
                .returns(clock.now().plusDays(90), ApiKeyEntity::getExpiresAt);
    }

    @Test
    @DisplayName("lets the owner choose when it expires, for a year at most")
    void lifetime() {
        storing();
        OffsetDateTime inAYear = clock.now().plusDays(365);

        assertThat(useCase.execute(dto(inAYear, "users:read"), CREATOR).getData().details().expiresAt())
                .isEqualTo(inAYear);
        assertThat(useCase.execute(dto(inAYear.plusSeconds(1), "users:read"), CREATOR))
                .returns(400, Result::getStatus)
                .returns(List.of(new FieldError("expiresAt", "must be in the next 365 days")), Result::getFieldErrors);
    }

    @Test
    @DisplayName("lets the key work from anywhere when nobody says from where")
    void everywhere() {
        storing();

        useCase.execute(new CreateApiKeyDTO("Payroll", Set.of("users:read"), null, null), CREATOR);

        verify(repository).insert(stored.capture());
        assertThat(stored.getValue().getNetworks()).isEmpty();
    }

    @Test
    @DisplayName("gives the key nothing that its owner cannot do")
    void permissions() {
        Result<NewApiKeyDTO> result =
                useCase.execute(dto(null, "users:read", "users:delete", "audit:read"), CREATOR);

        assertThat(result)
                .returns(403, Result::getStatus)
                .returns("You cannot give a key permissions that you do not have: audit:read, users:delete", Result::getError);
        verifyNoInteractions(repository, events);
    }

    @Test
    @DisplayName("refuses when the user has too many keys that work")
    void tooMany() {
        when(repository.countActive(CREATOR.userId(), clock.now())).thenReturn(25L);

        assertThat(useCase.execute(dto(null, "users:read"), CREATOR))
                .returns(409, Result::getStatus)
                .returns("too_many_api_keys", Result::getCode);
        verify(repository, never()).insert(any());
        verifyNoInteractions(events);
    }
}
