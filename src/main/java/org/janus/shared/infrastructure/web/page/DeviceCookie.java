package org.janus.shared.infrastructure.web.page;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.NewCookie;
import lombok.RequiredArgsConstructor;

import java.time.Duration;
import java.util.Optional;

/**
 * Tells the browser apart from others at the next login, whoever logs in.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class DeviceCookie {

    private static final String NAME = "janus-device";

    /**
     * No browser keeps a cookie for longer.
     */
    private static final Duration LIFETIME = Duration.ofDays(400);

    private final SiteCookies cookies;

    /**
     * @return what the browser that makes the request has
     */
    public Optional<String> token() {
        return cookies.read(NAME);
    }

    public NewCookie with(String token) {
        return cookies.write(NAME, token, (int) LIFETIME.toSeconds());
    }
}
