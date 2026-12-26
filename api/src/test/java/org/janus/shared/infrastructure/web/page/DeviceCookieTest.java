package org.janus.shared.infrastructure.web.page;

import jakarta.ws.rs.core.NewCookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@Tag("unit")
@DisplayName("The cookie that tells a browser apart")
@ExtendWith(MockitoExtension.class)
class DeviceCookieTest {

    @Mock
    SiteCookies cookies;

    @InjectMocks
    DeviceCookie cookie;

    @Test
    @DisplayName("has the token that a login gave to the browser")
    void reads() {
        when(cookies.read("janus-device")).thenReturn(Optional.of("token"));

        assertThat(cookie.token()).contains("token");
    }

    @Test
    @DisplayName("stays for as long as a browser keeps any")
    void lifetime() {
        NewCookie written = new NewCookie.Builder("written").build();
        when(cookies.write("janus-device", "token", 400 * 24 * 60 * 60)).thenReturn(written);

        assertThat(cookie.with("token")).isSameAs(written);
    }
}
