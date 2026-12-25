package org.janus.modules.social.adapter.out.provider;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.janus.modules.social.domain.profile.ProviderException;
import org.janus.shared.infrastructure.http.OutboundAnswer;
import org.janus.shared.infrastructure.http.OutboundHttp;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.stream.Collectors;

import static org.janus.modules.social.domain.profile.ProviderException.Kind.REFUSED;
import static org.janus.modules.social.domain.profile.ProviderException.Kind.UNAVAILABLE;

/**
 * Asks providers and reads what they answer, which is always JSON.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ProviderHttp {

    private static final int TOO_MANY_REQUESTS = 429;

    private final OutboundHttp http;
    private final JsonCodec json;

    /**
     * @param provider the id of it
     * @throws ProviderException when there is no good answer. The message has no secrets
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> ask(String provider, HttpRequest request) {
        return ask(provider, request, Map.class);
    }

    public <T> T ask(String provider, HttpRequest request, Class<T> type) {
        OutboundAnswer answer = send(provider, request);
        String page = request.uri().getPath();
        if (!answer.isGood()) {
            boolean unavailable = answer.status() >= 500 || answer.status() == TOO_MANY_REQUESTS;
            throw new ProviderException(unavailable ? UNAVAILABLE : REFUSED, "%s answered with %d%s".formatted(
                    page, answer.status(), errorIn(answer.body())), null);
        }
        return json.tryRead(answer.body(), type)
                .orElseThrow(() -> new ProviderException(REFUSED, page + " did not answer with JSON", null));
    }

    private OutboundAnswer send(String provider, HttpRequest request) {
        try {
            return http.send(provider, request);
        } catch (IOException problem) {
            throw new ProviderException(UNAVAILABLE, problem.getMessage(), null);
        }
    }

    /**
     * @return the code of RFC 6749. The descriptions may have anything, so they do not go to the log
     */
    private String errorIn(String body) {
        return json.tryRead(body, Map.class)
                .map(answer -> answer.get("error"))
                .filter(error -> error instanceof String code && code.matches("[\\w.-]{1,60}"))
                .map(" and %s"::formatted)
                .orElse("");
    }

    /**
     * @param parameters what is {@code null} is left out
     */
    public static URI address(String page, Map<String, String> parameters) {
        return URI.create(page + (page.contains("?") ? "&" : "?") + form(parameters));
    }

    public static HttpRequest.Builder post(String page, Map<String, String> form) {
        return HttpRequest.newBuilder(URI.create(page))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_FORM_URLENCODED)
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(form(form)));
    }

    public static HttpRequest.Builder get(String page) {
        return HttpRequest.newBuilder(URI.create(page)).header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON);
    }

    /**
     * @param token that the provider gave for the person
     */
    public static HttpRequest get(String page, String token) {
        return get(page).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).build();
    }

    /**
     * @return what proves in a header who asks, as RFC 6749 says in section 2.3.1
     */
    public static String basic(String clientId, String clientSecret) {
        String credentials = encode(clientId) + ":" + encode(clientSecret);
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private static String form(Map<String, String> parameters) {
        return parameters.entrySet().stream()
                .filter(parameter -> parameter.getValue() != null)
                .map(parameter -> encode(parameter.getKey()) + "=" + encode(parameter.getValue()))
                .collect(Collectors.joining("&"));
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
