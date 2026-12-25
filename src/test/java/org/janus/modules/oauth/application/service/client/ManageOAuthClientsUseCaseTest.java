package org.janus.modules.oauth.application.service.client;

import jakarta.enterprise.event.Event;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.modules.oauth.application.mapper.OAuthClientMapper;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.OAuthClientChanged;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.support.Snapshots;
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

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.list;
import static org.janus.modules.oauth.OAuthClientSamples.webApp;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageOAuthClientsUseCase")
class ManageOAuthClientsUseCaseTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();

    @Mock
    OAuthClientRepository repository;
    @Mock
    ClientSettingsPolicy policy;
    @Spy
    ChangeFinder changes = Snapshots.changeFinder();
    @Mock
    Event<DomainEvent> events;
    @Spy
    OAuthClientMapper mapper = Mappers.getMapper(OAuthClientMapper.class);

    @Captor
    ArgumentCaptor<DomainEvent> fired;

    @InjectMocks
    ManageOAuthClientsUseCase useCase;

    private OAuthClientEntity stored() {
        OAuthClientEntity client = webApp()
                .id(ID).clientId("shop").homePage("https://example.com").isTrusted(true).build();
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(client));
        return client;
    }

    private static OAuthClientSettingsDTO.OAuthClientSettingsDTOBuilder settings() {
        return OAuthClientSettingsDTO.builder()
                .name("Shop")
                .type(ClientType.CONFIDENTIAL)
                .grantTypes(Set.of(GrantType.AUTHORIZATION_CODE))
                .redirectUris(Set.of("https://shop.example.com/callback"));
    }

    @Test
    @DisplayName("replaces all the settings, also with nothing, and tells the others")
    void updates() {
        OAuthClientEntity client = stored();
        when(policy.checkOperator(client, OPERATOR)).thenReturn(Result.ok());
        when(policy.check(client, OPERATOR)).thenReturn(Result.ok());
        when(repository.save(client)).thenReturn(client);

        assertThat(useCase.update(ID, settings().build(), OPERATOR).getData()).isSameAs(client);

        InOrder order = inOrder(policy, repository, events);
        order.verify(policy).checkOperator(client, OPERATOR);
        order.verify(policy).check(client, OPERATOR);
        order.verify(repository).save(client);
        order.verify(events).fire(fired.capture());
        assertThat(fired.getValue()).isInstanceOfSatisfying(OAuthClientChanged.class, event -> assertThat(event)
                .returns("oauth-client.updated", OAuthClientChanged::type)
                .extracting(OAuthClientChanged::changes, list(FieldChange.class))
                .contains(
                        new FieldChange("homePage", "https://example.com", null),
                        new FieldChange("isTrusted", true, false)));
        assertThat(client)
                .returns("shop", OAuthClientEntity::getClientId)
                .returns("Shop", OAuthClientEntity::getName)
                .returns(Set.of(GrantType.AUTHORIZATION_CODE), OAuthClientEntity::getGrantTypes)
                .returns(Set.of("https://shop.example.com/callback"), OAuthClientEntity::getRedirectUris)
                .returns(Set.of(), OAuthClientEntity::getScopes)
                .returns(null, OAuthClientEntity::getHomePage)
                .returns(false, OAuthClientEntity::getIsTrusted);
    }

    @Test
    @DisplayName("does not change who the application is")
    void identity() {
        stored();

        assertThat(useCase.update(ID, settings().clientId("other").type(ClientType.PUBLIC).build(), OPERATOR))
                .returns(400, Result::getStatus)
                .extracting(Result::getFieldErrors, InstanceOfAssertFactories.list(FieldError.class))
                .containsExactly(
                        new FieldError("clientId", "cannot change"),
                        new FieldError("type", "cannot change"));

        verify(repository, never()).save(any());
        verifyNoInteractions(policy, events);
    }

    @Test
    @DisplayName("does not let an operator touch an application that can do more than them")
    void strongerApplication() {
        OAuthClientEntity client = stored();
        when(policy.checkOperator(client, OPERATOR)).thenReturn(Result.forbidden("No"));

        assertThat(useCase.update(ID, settings().build(), OPERATOR)).returns(403, Result::getStatus);
        assertThat(useCase.delete(ID, OPERATOR)).returns(403, Result::getStatus);

        verify(policy, never()).check(any(), any());
        verify(repository, never()).save(any());
        verify(repository, never()).deleteById(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("deletes an application and tells the others")
    void deletes() {
        OAuthClientEntity client = stored();
        when(policy.checkOperator(client, OPERATOR)).thenReturn(Result.ok());

        assertThat(useCase.delete(ID, OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(repository, events);
        order.verify(repository).deleteById(ID);
        order.verify(events).fire(new OAuthClientChanged(ID, "shop", Change.DELETED));
    }

    @Test
    @DisplayName("says when there is no such application")
    void unknown() {
        assertThat(useCase.findById(ID)).returns(404, Result::getStatus);
        assertThat(useCase.update(ID, settings().build(), OPERATOR)).returns(404, Result::getStatus);
        assertThat(useCase.delete(ID, OPERATOR)).returns(404, Result::getStatus);

        verifyNoInteractions(policy, events);
    }
}
