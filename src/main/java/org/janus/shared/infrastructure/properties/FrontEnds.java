package org.janus.shared.infrastructure.properties;

import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.List;
import java.util.Optional;

/**
 * The other sites whose pages may call the API (CORS). Quarkus also takes a star and patterns, which let in more than
 * somebody meant, and does not say anything about an address that never fits, such as one with a slash at the end.
 */
@Startup
@ApplicationScoped
public class FrontEnds {

    @Inject
    public FrontEnds(@ConfigProperty(name = "quarkus.http.cors.origins") Optional<List<String>> origins) {
        origins.orElse(List.of()).stream()
                .filter(origin -> !PublicAddress.isSite(origin))
                .findFirst()
                .ifPresent(origin -> {
                    throw new IllegalStateException("""
                            FRONT_URL must be the addresses of sites and nothing else, separated by commas, such as \
                            https://app.example.com, and one of them is "%s\"""".formatted(origin));
                });
    }
}
