package org.janus.modules.oauth;

import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.support.TestClock;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

/**
 * What users gave to applications, for the tests.
 */
public final class UserGrantSamples {

    private UserGrantSamples() {
    }

    /**
     * A user who logged in with a password at the start of the {@link TestClock}.
     */
    public static UserGrant.UserGrantBuilder grant() {
        OffsetDateTime start = TestClock.START.atOffset(ZoneOffset.UTC);
        return UserGrant.builder()
                .id(UUID.randomUUID())
                .clientId(UUID.randomUUID())
                .userId(UUID.randomUUID())
                .sessionId(UUID.randomUUID())
                .scopes(Set.of("openid"))
                .authentication(new Authentication(start, Set.of(AuthenticationMethod.PASSWORD)))
                .lastUsedAt(start)
                .expiresAt(start.plusDays(30));
    }
}
