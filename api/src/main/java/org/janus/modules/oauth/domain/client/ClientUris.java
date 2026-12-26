package org.janus.modules.oauth.domain.client;

import jakarta.annotation.Nullable;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Which addresses an application may have. A browser takes an authorization code to some of them, and a wrong one would
 * take it to somebody else.
 */
public final class ClientUris {

    private static final Set<String> SAME_DEVICE = Set.of("localhost", "127.0.0.1", "[::1]");

    private ClientUris() {
    }

    /**
     * @param uri where a browser returns to: a page, or an app on the device of the user (RFC 8252)
     * @return what is wrong with it, if anything is
     */
    public static Optional<String> problemOfRedirect(String uri) {
        return problemOf(uri, parsed -> isPage(parsed) ? problemOfScheme(parsed) : problemOfAppScheme(parsed));
    }

    /**
     * @param uri what the users see a link to
     * @return what is wrong with it, if anything is
     */
    public static Optional<String> problemOfPage(String uri) {
        return problemOf(uri, parsed -> isPage(parsed) ? problemOfScheme(parsed) : notPage());
    }

    /**
     * @param uri a server that Janus calls, which may be in an internal network
     * @return what is wrong with it, if anything is
     */
    public static Optional<String> problemOfServer(String uri) {
        return problemOf(uri, parsed -> isPage(parsed) ? Optional.empty() : notPage());
    }

    /**
     * An app on the device of the user listens to a port that nobody knows before, so any port will do there (RFC 8252,
     * section 7.3). Everything else has to be the same, letter by letter.
     *
     * @return whether a browser may take a code of this application there
     */
    public static boolean isRegistered(OAuthClientEntity client, String uri) {
        Optional<String> address = client.isPublic() ? addressOnDevice(uri) : Optional.empty();
        return client.getRedirectUris().stream().anyMatch(registered ->
                registered.equals(uri) || address.isPresent() && address.equals(addressOnDevice(registered)));
    }

    /**
     * @return the address without the port, or nothing when it is not on the device of the user
     */
    private static Optional<String> addressOnDevice(String text) {
        return problemOfRedirect(text).isPresent()
                ? Optional.empty()
                : Optional.of(URI.create(text))
                        .filter(uri -> "http".equals(uri.getScheme()) && SAME_DEVICE.contains(uri.getHost()))
                        .map(uri -> uri.getHost() + uri.getRawPath() + "?" + uri.getRawQuery());
    }

    /**
     * @return the address, with these parameters after the ones that it has
     */
    public static String withQuery(String uri, Map<String, String> parameters) {
        return parameters.isEmpty() ? uri : uri + (uri.contains("?") ? "&" : "?") + queryOf(parameters);
    }

    /**
     * Writes a space as {@code %20}, because some applications do not know the other way.
     *
     * @return the parameters, as they go in an address
     */
    public static String queryOf(Map<String, String> parameters) {
        return parameters.entrySet().stream()
                .map(parameter -> parameter.getKey() + "="
                        + URLEncoder.encode(parameter.getValue(), StandardCharsets.UTF_8).replace("+", "%20"))
                .collect(Collectors.joining("&"));
    }

    private static Optional<String> problemOf(String text, Function<URI, Optional<String>> next) {
        URI uri = parse(text);
        if (uri == null) {
            return Optional.of("must be a complete URI");
        }
        if (uri.getRawFragment() != null) {
            return Optional.of("must not have a fragment");
        }
        if (uri.getRawAuthority() != null && uri.getRawAuthority().contains("@")) {
            return Optional.of("must not have a user");
        }
        return isPage(uri) && uri.getHost() == null ? Optional.of("must have a host") : next.apply(uri);
    }

    @Nullable
    private static URI parse(String text) {
        try {
            URI uri = new URI(text);
            return uri.isAbsolute() && uri.toASCIIString().equals(text) ? uri : null;
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private static boolean isPage(URI uri) {
        return uri.getScheme().equals("https") || uri.getScheme().equals("http");
    }

    private static Optional<String> problemOfScheme(URI uri) {
        return uri.getScheme().equals("https") || SAME_DEVICE.contains(uri.getHost())
                ? Optional.empty()
                : Optional.of("must use https, except on the device of the user");
    }

    private static Optional<String> problemOfAppScheme(URI uri) {
        return uri.getScheme().contains(".")
                ? Optional.empty()
                : Optional.of("must have a scheme that no other application has, such as com.example.app");
    }

    private static Optional<String> notPage() {
        return Optional.of("must be the address of a page");
    }
}
