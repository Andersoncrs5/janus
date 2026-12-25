package org.janus.shared.infrastructure.web.page;

import io.quarkus.vertx.http.runtime.CurrentVertxRequest;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.core.Cookie;
import jakarta.ws.rs.core.NewCookie;
import org.janus.shared.infrastructure.properties.PublicAddressSamples;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SiteCookies")
class SiteCookiesTest {

    private static final String DOMAIN = "https://id.example.com";

    @Mock
    CurrentVertxRequest currentRequest;

    @Mock
    RoutingContext context;

    @Mock
    HttpServerRequest request;

    private SiteCookies cookies(String issuer) {
        return new SiteCookies(PublicAddressSamples.address(issuer), currentRequest);
    }

    @Test
    @DisplayName("only go to this site, over HTTPS, where no script can read them")
    void attributes() {
        assertThat(cookies(DOMAIN).write("pet", "cat", 600))
                .returns("__Host-pet", Cookie::getName)
                .returns("cat", Cookie::getValue)
                .returns("/", Cookie::getPath)
                .returns(null, Cookie::getDomain)
                .returns(true, NewCookie::isSecure)
                .returns(true, NewCookie::isHttpOnly)
                .returns(NewCookie.SameSite.LAX, NewCookie::getSameSite)
                .returns(600, NewCookie::getMaxAge);
    }

    @Test
    @DisplayName("work without HTTPS in development")
    void development() {
        assertThat(cookies("http://localhost:8080").write("pet", "cat", 600))
                .returns("pet", Cookie::getName)
                .returns(false, NewCookie::isSecure);
    }

    @Test
    @DisplayName("go away when the browser has to forget them")
    void forgets() {
        assertThat(cookies(DOMAIN).forget("pet"))
                .returns("__Host-pet", Cookie::getName)
                .returns("", Cookie::getValue)
                .returns("/", Cookie::getPath)
                .returns(true, NewCookie::isSecure)
                .returns(0, NewCookie::getMaxAge);
    }

    @Test
    @DisplayName("come back with every request of the browser")
    void reads() {
        when(currentRequest.getCurrent()).thenReturn(context);
        when(context.request()).thenReturn(request);
        when(request.getCookie("__Host-pet")).thenReturn(
                io.vertx.core.http.Cookie.cookie("__Host-pet", "cat"), null,
                io.vertx.core.http.Cookie.cookie("__Host-pet", ""));

        assertThat(cookies(DOMAIN).read("pet")).contains("cat");
        assertThat(cookies(DOMAIN).read("pet")).as("no cookie").isEmpty();
        assertThat(cookies(DOMAIN).read("pet")).as("an empty cookie").isEmpty();
    }
}
