package org.janus.modules.oauth.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.domain.login.Consent;
import org.janus.modules.oauth.port.out.ConsentRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("ConsentRepositoryJdbc")
class ConsentRepositoryJdbcTest extends BaseTest {

    @Inject
    ConsentRepository repository;

    private UUID application() {
        return oauthClients.insert(OAuthClientSamples.webApp().build()).getId();
    }

    @Test
    @DisplayName("adds what the user allows to what they had allowed before")
    void adds() {
        UUID user = initUser().getId();
        UUID shop = application();
        assertThat(repository.scopesOf(user, shop)).isEmpty();

        repository.add(user, shop, Set.of("openid", "email"));
        repository.add(user, shop, Set.of("openid", "orders:read"));

        assertThat(repository.scopesOf(user, shop)).containsExactlyInAnyOrder("email", "openid", "orders:read");
    }

    @Test
    @DisplayName("does not mix users or applications")
    void separate() {
        UUID ana = initUser().getId();
        UUID shop = application();
        repository.add(ana, shop, Set.of("openid"));

        assertThat(repository.scopesOf(initUser().getId(), shop)).isEmpty();
        assertThat(repository.scopesOf(ana, application())).isEmpty();
    }

    @Test
    @DisplayName("knows everything that a user allowed, until the user takes it back")
    void ofUser() {
        UUID ana = initUser().getId();
        UUID shop = application();
        repository.add(ana, shop, Set.of("openid", "email"));
        repository.add(initUser().getId(), shop, Set.of("openid"));

        assertThat(repository.findByUserId(ana)).singleElement()
                .returns(shop, Consent::clientId)
                .returns(Set.of("openid", "email"), Consent::scopes)
                .extracting(Consent::allowedAt).isNotNull();

        assertThat(repository.delete(ana, shop)).isTrue();
        assertThat(repository.delete(ana, shop)).isFalse();
        assertThat(repository.findByUserId(ana)).isEmpty();
    }
}
