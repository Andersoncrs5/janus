package org.janus.shared.infrastructure.web.page;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.NewCookie;
import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Keeps the login of a person in the browser.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SessionCookie {

    private static final String NAME = "janus-session";

    private final SiteCookies cookies;
    private final Clock clock;

    /**
     * @return what the browser that makes the request has
     */
    public Optional<String> token() {
        return cookies.read(NAME);
    }

    /**
     * @param expiresAt when the browser forgets it, {@code null} to do that as soon as it closes
     */
    public NewCookie with(String token, @Nullable OffsetDateTime expiresAt) {
        int maxAge = expiresAt == null
                ? NewCookie.DEFAULT_MAX_AGE
                : (int) Duration.between(clock.instant(), expiresAt.toInstant()).toSeconds();
        return cookies.write(NAME, token, maxAge);
    }

    public NewCookie forget() {
        return cookies.forget(NAME);
    }
}
