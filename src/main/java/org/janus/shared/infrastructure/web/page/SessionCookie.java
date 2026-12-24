package org.janus.shared.infrastructure.web.page;

import io.quarkus.vertx.http.runtime.CurrentVertxRequest;
import io.vertx.core.http.Cookie;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.NewCookie;
import lombok.RequiredArgsConstructor;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Keeps the login of a person in the browser. No script can read it, and the browser only sends it to this site.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SessionCookie {

    private static final String NAME = "janus-session";

    private final PublicAddress address;
    private final CurrentVertxRequest currentRequest;
    private final Clock clock;

    /**
     * @return what the browser that makes the request has
     */
    public Optional<String> token() {
        return Optional.ofNullable(currentRequest.getCurrent().request().getCookie(name()))
                .map(Cookie::getValue)
                .filter(token -> !token.isEmpty());
    }

    /**
     * @param expiresAt when the browser forgets it, {@code null} to do that as soon as it closes
     */
    public NewCookie with(String token, @Nullable OffsetDateTime expiresAt) {
        int maxAge = expiresAt == null
                ? NewCookie.DEFAULT_MAX_AGE
                : (int) Duration.between(clock.instant(), expiresAt.toInstant()).toSeconds();
        return of(token, maxAge);
    }

    public NewCookie forget() {
        return of("", 0);
    }

    private NewCookie of(String value, int maxAge) {
        return new NewCookie.Builder(name())
                .value(value)
                .path("/")
                .secure(address.isEncrypted())
                .httpOnly(true)
                // The links of the applications bring it, and the forms of other sites do not
                .sameSite(NewCookie.SameSite.LAX)
                .maxAge(maxAge)
                .build();
    }

    /**
     * With this prefix a browser only takes the cookie from this very domain, and not from another one under it.
     */
    private String name() {
        return address.isEncrypted() ? "__Host-" + NAME : NAME;
    }
}
