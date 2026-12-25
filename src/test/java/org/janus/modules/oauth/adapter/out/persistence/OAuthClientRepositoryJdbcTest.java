package org.janus.modules.oauth.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.assertj.core.api.recursive.comparison.RecursiveComparisonConfiguration;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.application.dto.client.OAuthClientFilterDTO;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.janus.modules.oauth.OAuthClientSamples.mobileApp;
import static org.janus.modules.oauth.OAuthClientSamples.service;
import static org.janus.modules.oauth.OAuthClientSamples.webApp;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("OAuthClientRepositoryJdbc")
class OAuthClientRepositoryJdbcTest extends BaseTest {

    @Inject
    OAuthClientRepository repository;

    @Test
    @DisplayName("keeps everything about an application, and the order of the audiences")
    void keeps() {
        OAuthClientEntity client = repository.insert(webApp()
                .audiences(List.of("https://b.example.com", "https://a.example.com"))
                .postLogoutRedirectUris(Set.of("https://app.example.com/bye"))
                .backchannelLogoutUri("https://app.example.com/logout")
                .homePage("https://example.com")
                .privacyPolicy("https://example.com/privacy")
                .terms("https://example.com/terms")
                .requiresPkce(false)
                .isTrusted(true)
                .isActive(false)
                .build());

        assertThat(repository.findByClientId(client.getClientId())).get()
                .usingRecursiveComparison(RecursiveComparisonConfiguration.builder()
                        .withComparatorForType(OffsetDateTime.timeLineOrder(), OffsetDateTime.class).build())
                .isEqualTo(client);
        assertThat(repository.findByClientId("unknown")).isEmpty();
    }

    @Test
    @DisplayName("does not find an application that is gone, and never gives its id to another one")
    void deleted() {
        OAuthClientEntity client = repository.insert(service().build());
        repository.deleteById(client.getId());

        assertThat(repository.findByClientId(client.getClientId())).isEmpty();
        assertThatThrownBy(() -> repository.insert(service().clientId(client.getClientId()).build()))
                .isInstanceOfSatisfying(DataIntegrityViolationException.class, violation ->
                        assertThat(violation.getConstraint()).contains("uk_oauth_clients_client_id"));
    }

    static Stream<Arguments> filters() {
        return Stream.of(
                filter("the client id", client -> OAuthClientFilterDTO.builder().clientId(client.getClientId())),
                filter("a part of the name", client -> OAuthClientFilterDTO.builder().name("THE one")),
                filter("the type", client -> OAuthClientFilterDTO.builder().type(ClientType.PUBLIC)),
                filter("how it gets tokens", client ->
                        OAuthClientFilterDTO.builder().grantType(GrantType.AUTHORIZATION_CODE)),
                filter("a scope", client -> OAuthClientFilterDTO.builder().scope("email")),
                filter("whether it is active", client -> OAuthClientFilterDTO.builder().isActive(true)));
    }

    private static Arguments filter(
            String name, Function<OAuthClientEntity, OAuthClientFilterDTO.OAuthClientFilterDTOBuilder<?, ?>> filter) {
        return argumentSet(name, filter);
    }

    @ParameterizedTest
    @MethodSource("filters")
    @DisplayName("narrows the listing by")
    void filters(Function<OAuthClientEntity, OAuthClientFilterDTO.OAuthClientFilterDTOBuilder<?, ?>> filter) {
        OAuthClientEntity wanted = repository.insert(mobileApp().name("The one that we want").build());
        OAuthClientEntity other = repository.insert(service("users:read").isActive(false).build());

        assertThat(repository.findAll(filter.apply(wanted).size(100).build()).getContent())
                .extracting(OAuthClientEntity::getId)
                .contains(wanted.getId())
                .doesNotContain(other.getId());
    }

    @Test
    @DisplayName("finds several applications at once, without the ones that are gone")
    void several() {
        OAuthClientEntity shop = repository.insert(OAuthClientSamples.webApp().build());
        OAuthClientEntity payroll = repository.insert(service().build());
        OAuthClientEntity gone = repository.insert(service().build());
        repository.deleteById(gone.getId());

        assertThat(repository.findAllByIds(Set.of(shop.getId(), payroll.getId(), gone.getId())))
                .extracting(OAuthClientEntity::getId).containsExactlyInAnyOrder(shop.getId(), payroll.getId());
        assertThat(repository.findAllByIds(Set.of())).isEmpty();
    }
}
