package org.janus.modules.oauth.adapter.out.http;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.port.out.LogoutSender;
import org.janus.shared.infrastructure.http.OutboundHttp;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Sends logout tokens as OpenID Connect Back-Channel Logout 1.0, section 2.5, says.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class HttpLogoutSender implements LogoutSender {

    private final OutboundHttp http;

    @Override
    public Optional<String> send(String url, String logoutToken) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_FORM_URLENCODED)
                .POST(HttpRequest.BodyPublishers.ofString(
                        "logout_token=" + URLEncoder.encode(logoutToken, StandardCharsets.UTF_8)))
                .build();
        try {
            int status = http.tell("application", request);
            return status >= 200 && status < 300 ? Optional.empty() : Optional.of("HTTP " + status);
        } catch (IOException problem) {
            return Optional.of(problem.getMessage());
        }
    }
}
