package org.janus.modules.social.adapter.out.provider;

import lombok.Builder;

import java.util.Map;
import java.util.Set;

/**
 * @param loginPage where people log in
 * @param tokenPage where Janus changes the code for a token
 * @param scope     what Janus asks for, in one text because some providers have their own way to join them
 * @param more      what else goes with people to the provider
 */
@Builder
public record OAuthSettings(
        String id,
        String name,
        String loginPage,
        String tokenPage,
        String clientId,
        String clientSecret,
        String scope,
        Map<String, String> more,
        Set<Quirk> quirks
) {

    public OAuthSettings {
        more = more == null ? Map.of() : Map.copyOf(more);
        quirks = quirks == null ? Set.of() : Set.copyOf(quirks);
    }

    public boolean has(Quirk quirk) {
        return quirks.contains(quirk);
    }
}
