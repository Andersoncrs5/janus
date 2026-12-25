package org.janus.modules.oauth.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.UserGrantRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("UserGrantRepositoryJdbc")
class UserGrantRepositoryJdbcTest extends BaseTest {

    private static final OffsetDateTime NOW = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);

    @Inject
    UserGrantRepository repository;

    private UserGrant.UserGrantBuilder grant() {
        UUID userId = initUser().getId();
        return UserGrantSamples.grant()
                .clientId(oauthClients.insert(OAuthClientSamples.webApp().build()).getId())
                .userId(userId)
                .sessionId(initSession(userId).getId())
                .lastUsedAt(NOW)
                .expiresAt(NOW.plusDays(30));
    }

    static Stream<Arguments> grants() {
        return Stream.of(
                argumentSet("for one API", "https://api.example.org", Set.of("openid", "orders:read")),
                argumentSet("for the API that the application says each time", null, Set.of("offline_access")));
    }

    @ParameterizedTest
    @MethodSource("grants")
    @DisplayName("keeps what the application got")
    void keeps(String resource, Set<String> scopes) {
        UserGrant grant = grant().resource(resource).scopes(scopes).build();

        repository.insert(grant);

        assertThat(repository.findActive(grant.id(), NOW)).contains(grant);
        assertThat(repository.findActive(UUID.randomUUID(), NOW)).isEmpty();
    }

    @Test
    @DisplayName("does not find a grant that is over")
    void over() {
        UserGrant grant = grant().build();
        repository.insert(grant);

        assertThat(repository.findActive(grant.id(), grant.expiresAt())).isEmpty();
        assertThat(repository.revoke(grant.id())).contains(grant);

        assertThat(repository.findActive(grant.id(), NOW)).isEmpty();
        assertThat(repository.revoke(grant.id())).isEmpty();
    }

    @Test
    @DisplayName("keeps a grant without the session, which the job deletes before")
    void withoutSession() {
        UserGrant grant = grant().build();
        repository.insert(grant);

        sessionRepository.deleteForceById(grant.sessionId());

        assertThat(repository.findActive(grant.id(), NOW)).get().returns(null, UserGrant::sessionId);
    }

    @Test
    @DisplayName("remembers when an application was last there")
    void uses() {
        UserGrant grant = grant().build();
        repository.insert(grant);

        repository.use(grant.id(), NOW.plusDays(1));

        assertThat(repository.findActive(grant.id(), NOW)).get().returns(NOW.plusDays(1), UserGrant::lastUsedAt);
    }

    @Test
    @DisplayName("ends all the grants of one user")
    void revokesAll() {
        UserGrant grant = grant().build();
        UserGrant another = grant.toBuilder().id(UUID.randomUUID()).build();
        UserGrant ofSomebodyElse = grant().build();
        List.of(grant, another, ofSomebodyElse).forEach(repository::insert);

        assertThat(repository.revokeAllByUserId(grant.userId())).containsExactlyInAnyOrder(grant, another);
        assertThat(repository.revokeAllByUserId(grant.userId())).isEmpty();

        assertThat(repository.findActive(grant.id(), NOW)).isEmpty();
        assertThat(repository.findActive(another.id(), NOW)).isEmpty();
        assertThat(repository.findActive(ofSomebodyElse.id(), NOW)).contains(ofSomebodyElse);
    }

    @Test
    @DisplayName("finds and ends what one application got from a user")
    void ofApplication() {
        UserGrant grant = grant().build();
        UserGrant ofAnotherClient = grant.toBuilder().id(UUID.randomUUID())
                .clientId(oauthClients.insert(OAuthClientSamples.webApp().build()).getId()).build();
        UserGrant expired = grant.toBuilder().id(UUID.randomUUID()).expiresAt(NOW).build();
        UserGrant ofSomebodyElse = grant().build();
        List.of(grant, ofAnotherClient, expired, ofSomebodyElse).forEach(repository::insert);
        assertThat(repository.findActiveByUserId(grant.userId(), NOW))
                .containsExactlyInAnyOrder(grant, ofAnotherClient);

        assertThat(repository.revokeAllByUserIdAndClientId(grant.userId(), grant.clientId()))
                .containsExactlyInAnyOrder(grant, expired);

        assertThat(repository.findActiveByUserId(grant.userId(), NOW)).containsExactly(ofAnotherClient);
        assertThat(repository.findActive(ofSomebodyElse.id(), NOW)).isPresent();
    }

    @Test
    @DisplayName("finds what applications got in a session, and ends what does not go on without it")
    void ofSession() {
        UserGrant bound = grant().build();
        UserGrant offline = bound.toBuilder().id(UUID.randomUUID()).scopes(Set.of("openid", "offline_access")).build();
        UserGrant ofAnotherSession = bound.toBuilder().id(UUID.randomUUID())
                .sessionId(initSession(bound.userId()).getId()).build();
        List.of(bound, offline, ofAnotherSession).forEach(repository::insert);
        assertThat(repository.findActiveBySessionId(bound.sessionId(), NOW))
                .containsExactlyInAnyOrder(bound, offline);

        repository.revokeBoundTo(bound.sessionId());

        assertThat(repository.findActiveBySessionId(bound.sessionId(), NOW)).containsExactly(offline);
        assertThat(repository.findActive(ofAnotherSession.id(), NOW)).isPresent();
    }
}
