package org.janus.shared.infrastructure.http;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Writes parameters as HTML forms do ({@code application/x-www-form-urlencoded}), for a body or for an address.
 */
public final class FormEncoding {

    private FormEncoding() {
    }

    /**
     * @param parameters in the order in which they go. The ones that are {@code null} stay out
     */
    public static String write(Map<String, String> parameters) {
        return parameters.entrySet().stream()
                .filter(parameter -> parameter.getValue() != null)
                .map(parameter -> encode(parameter.getKey()) + "=" + encode(parameter.getValue()))
                .collect(Collectors.joining("&"));
    }

    /**
     * @return the address with these parameters after the ones that it has
     */
    public static String append(String address, Map<String, String> parameters) {
        return address + (address.contains("?") ? "&" : "?") + write(parameters);
    }

    public static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
