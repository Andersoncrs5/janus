package org.janus.shared.infrastructure.web.page;

import io.quarkus.vertx.http.runtime.CurrentVertxRequest;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.core.Cookie;
import jakarta.ws.rs.core.NewCookie;
import org.janus.shared.infrastructure.properties.PublicAddressSamples;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SessionCookie")
class SessionCookieTest {

    private static final String DOMAIN = "https://id.example.com";
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);

    @Mock
    CurrentVertxRequest currentRequest;
    @Mock
    RoutingContext context;
    @Mock
    HttpServerRequest request;

    private SessionCookie cookie(String issuer) {
        return new SessionCookie(PublicAddressSamples.address(issuer), currentRequest, new TestClock());
    }

    @Test
    @DisplayName("only goes to this site, over HTTPS, where no script can read it")
    void attributes() {
        assertThat(cookie(DOMAIN).with("token", null))
                .returns("__Host-janus-session", Cookie::getName)
                .returns("token", Cookie::getValue)
                .returns("/", Cookie::getPath)
                .returns(null, Cookie::getDomain)
                .returns(true, NewCookie::isSecure)
                .returns(true, NewCookie::isHttpOnly)
                .returns(NewCookie.SameSite.LAX, NewCookie::getSameSite)
                .returns(NewCookie.DEFAULT_MAX_AGE, NewCookie::getMaxAge);
    }

    @Test
    @DisplayName("works without HTTPS in development")
    void development() {
        assertThat(cookie("http://localhost:8080").with("token", null))
                .returns("janus-session", Cookie::getName)
                .returns(false, NewCookie::isSecure);
    }

    @Test
    @DisplayName("lasts as long as it is told, and no time at all when the browser has to forget it")
    void lifetime() {
        assertThat(cookie(DOMAIN).with("token", NOW.plusDays(30)).getMaxAge()).isEqualTo(30 * 24 * 60 * 60);
        assertThat(cookie(DOMAIN).forget())
                .returns("__Host-janus-session", Cookie::getName)
                .returns("", Cookie::getValue)
                .returns("/", Cookie::getPath)
                .returns(true, NewCookie::isSecure)
                .returns(0, NewCookie::getMaxAge);
    }

    @Test
    @DisplayName("comes back with every request of the browser")
    void reads() {
        when(currentRequest.getCurrent()).thenReturn(context);
        when(context.request()).thenReturn(request);
        when(request.getCookie("__Host-janus-session"))
                .thenReturn(io.vertx.core.http.Cookie.cookie("__Host-janus-session", "token"), null,
                        io.vertx.core.http.Cookie.cookie("__Host-janus-session", ""));

        assertThat(cookie(DOMAIN).token()).contains("token");
        assertThat(cookie(DOMAIN).token()).as("no cookie").isEmpty();
        assertThat(cookie(DOMAIN).token()).as("an empty cookie").isEmpty();
    }
}
