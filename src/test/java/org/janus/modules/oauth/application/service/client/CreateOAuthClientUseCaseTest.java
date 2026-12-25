package org.janus.modules.oauth.application.service.client;

import jakarta.enterprise.event.Event;
import org.janus.modules.oauth.application.dto.client.NewClientSecretDTO;
import org.janus.modules.oauth.application.dto.client.NewOAuthClientDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.modules.oauth.application.mapper.OAuthClientMapper;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.OAuthClientChanged;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.exception.DataIntegrityViolationException.Kind;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CreateOAuthClientUseCase")
class CreateOAuthClientUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();

    @Mock
    OAuthClientRepository repository;
    @Mock
    ClientSecretIssuer secrets;
    @Mock
    ClientSettingsPolicy policy;
    @Mock
    Event<DomainEvent> events;
    @Spy
    OAuthClientMapper mapper = Mappers.getMapper(OAuthClientMapper.class);

    @InjectMocks
    CreateOAuthClientUseCase useCase;

    @Captor
    ArgumentCaptor<OAuthClientEntity> stored;

    private static OAuthClientSettingsDTO.OAuthClientSettingsDTOBuilder settings() {
        return OAuthClientSettingsDTO.builder()
                .clientId("billing")
                .name(" Billing ")
                .type(ClientType.CONFIDENTIAL)
                .grantTypes(Set.of(GrantType.CLIENT_CREDENTIALS))
                .scopes(Set.of("users:read"));
    }

    private void allowed() {
        when(policy.check(any(), eq(OPERATOR))).thenReturn(Result.ok());
    }

    private void storing() {
        when(repository.insert(any())).then(call -> {
            OAuthClientEntity client = call.getArgument(0);
            client.setId(UUID.randomUUID());
            return client;
        });
    }

    @Test
    @DisplayName("creates the application, tells the others, and shows its secret once")
    void confidential() {
        allowed();
        storing();
        when(secrets.issue(any(), isNull())).thenReturn(new NewClientSecretDTO(null, "a secret"));

        Result<NewOAuthClientDTO> result = useCase.execute(settings().build(), OPERATOR);

        InOrder order = inOrder(policy, repository, secrets, events);
        order.verify(policy).check(stored.capture(), eq(OPERATOR));
        order.verify(repository).insert(stored.getValue());
        order.verify(events).fire(new OAuthClientChanged(stored.getValue().getId(), "billing", Change.CREATED));
        order.verify(secrets).issue(stored.getValue().getId(), null);

        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData().client()).isEqualTo(mapper.toDTO(stored.getValue()));
        assertThat(result.getData().clientSecret()).isEqualTo("a secret");
        assertThat(result.getData().toString()).doesNotContain("a secret");
        assertThat(stored.getValue())
                .returns("billing", OAuthClientEntity::getClientId)
                .returns("Billing", OAuthClientEntity::getName)
                .returns(Set.of("users:read"), OAuthClientEntity::getScopes);
    }

    @Test
    @DisplayName("gives a public application a random id, when it does not choose one, and no secret")
    void publicOne() {
        allowed();
        storing();

        Result<NewOAuthClientDTO> result = useCase.execute(settings()
                .clientId(null).type(ClientType.PUBLIC).build(), OPERATOR);

        verify(repository).insert(stored.capture());
        assertThat(UUID.fromString(stored.getValue().getClientId())).isNotNull();
        assertThat(result.getData().clientSecret()).isNull();
        verifyNoInteractions(secrets);
    }

    @Test
    @DisplayName("fills what is missing with the safest value")
    void defaults() {
        allowed();
        storing();

        useCase.execute(settings().type(ClientType.PUBLIC).scopes(null).build(), OPERATOR);

        verify(repository).insert(stored.capture());
        assertThat(stored.getValue())
                .returns(true, OAuthClientEntity::getRequiresPkce)
                .returns(false, OAuthClientEntity::getIsTrusted)
                .returns(true, OAuthClientEntity::getIsActive)
                .returns(Set.of(), OAuthClientEntity::getScopes)
                .returns(List.of(), OAuthClientEntity::getAudiences)
                .returns(Set.of(), OAuthClientEntity::getRedirectUris)
                .returns(Set.of(), OAuthClientEntity::getPostLogoutRedirectUris);
    }

    @Test
    @DisplayName("creates nothing that the rules do not allow")
    void refused() {
        when(policy.check(any(), eq(OPERATOR))).thenReturn(Result.forbidden("No"));

        assertThat(useCase.execute(settings().build(), OPERATOR))
                .returns(403, Result::getStatus)
                .returns("No", Result::getError);

        verifyNoInteractions(repository, secrets, events);
    }

    @Test
    @DisplayName("never uses the same id twice")
    void taken() {
        allowed();
        when(repository.insert(any())).thenThrow(violationOf(Kind.UNIQUE, "uk_oauth_clients_client_id"));

        assertThat(useCase.execute(settings().build(), OPERATOR))
                .returns(409, Result::getStatus)
                .returns("Another application has, or had, this client id", Result::getError);

        verifyNoInteractions(secrets, events);
    }

    @Test
    @DisplayName("does not let an application look like a user to who reads its tokens")
    void lookingLikeUser() {
        assertThat(useCase.execute(settings().clientId(UUID.randomUUID().toString()).build(), OPERATOR))
                .returns(400, Result::getStatus)
                .extracting(Result::getFieldErrors)
                .isEqualTo(List.of(new FieldError("clientId", "cannot be a UUID, which is what users have")));

        verifyNoInteractions(policy, repository, secrets, events);
    }
}
