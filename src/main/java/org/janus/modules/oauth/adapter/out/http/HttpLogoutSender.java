package org.janus.modules.oauth.adapter.out.http;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import org.janus.modules.oauth.port.out.LogoutSender;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

/**
 * Sends logout tokens as OpenID Connect Back-Channel Logout 1.0, section 2.5, says.
 */
@ApplicationScoped
public class HttpLogoutSender implements LogoutSender {

    private static final Duration PATIENCE = Duration.ofSeconds(10);

    private final Duration patience;
    private final HttpClient http;

    public HttpLogoutSender() {
        this(PATIENCE);
    }

    HttpLogoutSender(Duration patience) {
        this.patience = patience;
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public Optional<String> send(String url, String logoutToken) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(patience)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_FORM_URLENCODED)
                .POST(HttpRequest.BodyPublishers.ofString(
                        "logout_token=" + URLEncoder.encode(logoutToken, StandardCharsets.UTF_8)))
                .build();
        try {
            return problemOf(http.send(request, HttpResponse.BodyHandlers.ofInputStream()));
        } catch (IOException problem) {
            return Optional.of(problem.toString());
        } catch (InterruptedException problem) {
            Thread.currentThread().interrupt();
            return Optional.of(problem.toString());
        }
    }

    /**
     * Only the status counts. Nobody reads the rest, which may never end.
     */
    private static Optional<String> problemOf(HttpResponse<InputStream> response) throws IOException {
        response.body().close();
        int status = response.statusCode();
        return status >= 200 && status < 300 ? Optional.empty() : Optional.of("HTTP " + status);
    }
}
