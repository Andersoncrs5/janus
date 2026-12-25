package org.janus.shared.infrastructure.web.page;

import jakarta.ws.rs.core.NewCookie;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SessionCookie")
class SessionCookieTest {

    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);

    @Mock
    SiteCookies cookies;

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    SessionCookie cookie;

    @Test
    @DisplayName("has the token of the browser")
    void reads() {
        when(cookies.read("janus-session")).thenReturn(Optional.of("token"));

        assertThat(cookie.token()).contains("token");
    }

    @Test
    @DisplayName("lasts as long as it is told, or until the browser closes")
    void lifetime() {
        NewCookie month = new NewCookie.Builder("month").build();
        NewCookie open = new NewCookie.Builder("open").build();
        when(cookies.write("janus-session", "token", 30 * 24 * 60 * 60)).thenReturn(month);
        when(cookies.write("janus-session", "token", NewCookie.DEFAULT_MAX_AGE)).thenReturn(open);

        assertThat(cookie.with("token", NOW.plusDays(30))).isSameAs(month);
        assertThat(cookie.with("token", null)).isSameAs(open);
    }

    @Test
    @DisplayName("goes away with the login")
    void forgets() {
        NewCookie none = new NewCookie.Builder("none").build();
        when(cookies.forget("janus-session")).thenReturn(none);

        assertThat(cookie.forget()).isSameAs(none);
    }
}
