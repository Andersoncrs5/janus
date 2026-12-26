package org.janus.shared.infrastructure.properties;

import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;
import java.util.Set;

/**
 * Where people and other systems find this installation. It has a domain of its own, because the cookies and the passkeys
 * are of the whole domain.
 */
@Startup
@ApplicationScoped
public class PublicAddress {

    private final URI uri;

    @Inject
    public PublicAddress(TokenProperties properties) {
        this.uri = parse(properties.issuer())
                .orElseThrow(() -> new IllegalStateException("""
                        JANUS_ISSUER must be the address of the site and nothing else, such as https://id.example.com, \
                        and it is "%s\"""".formatted(properties.issuer())));
    }

    /**
     * @return whether it is the address of a site and nothing else, as a browser writes it in {@code Origin}
     */
    static boolean isSite(String address) {
        return parse(address).isPresent();
    }

    private static Optional<URI> parse(String issuer) {
        try {
            URI uri = new URI(issuer);
            boolean site = Set.of("http", "https").contains(String.valueOf(uri.getScheme()))
                    && uri.getHost() != null
                    && issuer.equals(originOf(uri));
            return site ? Optional.of(uri) : Optional.empty();
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }

    private static String originOf(URI uri) {
        String origin = uri.getScheme() + "://" + uri.getHost();
        return uri.getPort() == -1 ? origin : origin + ":" + uri.getPort();
    }

    public String origin() {
        return originOf(uri);
    }

    public String host() {
        return uri.getHost();
    }

    public boolean isEncrypted() {
        return uri.getScheme().equals("https");
    }

    /**
     * @param path starts with a slash
     */
    public String of(String path) {
        return origin() + path;
    }
}
