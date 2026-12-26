package org.janus.modules.oauth.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.domain.login.OAuthRefreshToken;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.OAuthRefreshTokenRepository;
import org.janus.modules.oauth.port.out.UserGrantRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("OAuthRefreshTokenRepositoryJdbc")
class OAuthRefreshTokenRepositoryJdbcTest extends BaseTest {

    private static final OffsetDateTime EXPIRES = OffsetDateTime.parse("2030-01-31T00:00:00Z");

    @Inject
    OAuthRefreshTokenRepository repository;

    @Inject
    UserGrantRepository grants;

    private UserGrant grant() {
        SessionEntity session = initSession(initUser().getId());
        UserGrant grant = UserGrantSamples.grant()
                .clientId(oauthClients.insert(OAuthClientSamples.webApp().build()).getId())
                .userId(session.getUserId())
                .sessionId(session.getId())
                .build();
        grants.insert(grant);
        return grant;
    }

    @Test
    @DisplayName("remembers what a token gives, and when it was used first")
    void uses() {
        UserGrant grant = grant();
        repository.insert("hash", grant.id(), EXPIRES);
        assertThat(repository.findForUpdate("hash")).contains(new OAuthRefreshToken(grant.id(), null, EXPIRES));

        OffsetDateTime now = OffsetDateTime.parse("2030-01-02T00:00:00Z");
        repository.use("hash", now);
        repository.use("hash", now.plusSeconds(5));

        assertThat(repository.findForUpdate("hash")).contains(new OAuthRefreshToken(grant.id(), now, EXPIRES));
        assertThat(repository.findForUpdate("another")).isEmpty();
        assertThat(repository.find("hash")).contains(new OAuthRefreshToken(grant.id(), now, EXPIRES));
        assertThat(repository.find("another")).isEmpty();
    }
}
