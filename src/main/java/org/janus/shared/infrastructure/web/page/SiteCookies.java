package org.janus.shared.infrastructure.web.page;

import io.quarkus.vertx.http.runtime.CurrentVertxRequest;
import io.vertx.core.http.Cookie;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.NewCookie;
import lombok.RequiredArgsConstructor;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.util.Optional;

/**
 * Keeps things in the browser. No script can read them, and the browser only sends them to this site.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SiteCookies {

    private final PublicAddress address;
    private final CurrentVertxRequest currentRequest;

    /**
     * @return what the browser that makes the request has
     */
    public Optional<String> read(String name) {
        return Optional.ofNullable(currentRequest.getCurrent().request().getCookie(fullName(name)))
                .map(Cookie::getValue)
                .filter(value -> !value.isEmpty());
    }

    /**
     * @param maxAge in seconds, or {@link NewCookie#DEFAULT_MAX_AGE} until the browser closes
     */
    public NewCookie write(String name, String value, int maxAge) {
        return new NewCookie.Builder(fullName(name))
                .value(value)
                .path("/")
                .secure(address.isEncrypted())
                .httpOnly(true)
                // The links of other sites bring it, and their forms do not
                .sameSite(NewCookie.SameSite.LAX)
                .maxAge(maxAge)
                .build();
    }

    public NewCookie forget(String name) {
        return write(name, "", 0);
    }

    /**
     * With this prefix a browser only takes the cookie from this very domain, and not from another one under it.
     */
    private String fullName(String name) {
        return address.isEncrypted() ? "__Host-" + name : name;
    }
}
