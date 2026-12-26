package org.janus.modules.social.adapter.out.provider;

import lombok.Builder;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * @param issuer       who signs the ID tokens. What it says about itself is below this address
 * @param clientSecret is asked for each time, because it may be one that does not last
 * @param more         what else goes with people to the provider
 */
@Builder
public record OidcSettings(
        String id,
        String name,
        String issuer,
        String clientId,
        Supplier<String> clientSecret,
        List<String> scopes,
        Map<String, String> more,
        Set<Quirk> quirks
) {

    private static final List<String> SCOPES = List.of("openid", "email", "profile");

    public OidcSettings {
        scopes = scopes == null ? SCOPES : List.copyOf(scopes);
        more = more == null ? Map.of() : Map.copyOf(more);
        quirks = quirks == null ? Set.of() : Set.copyOf(quirks);
    }

    public String metadata() {
        return issuer + "/.well-known/openid-configuration";
    }

    public boolean has(Quirk quirk) {
        return quirks.contains(quirk);
    }
}
