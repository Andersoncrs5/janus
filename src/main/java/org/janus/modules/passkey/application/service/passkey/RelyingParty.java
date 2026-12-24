package org.janus.modules.passkey.application.service.passkey;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.Getter;
import org.janus.shared.infrastructure.properties.BrandProperties;
import org.janus.shared.infrastructure.properties.PasskeyProperties;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.util.HashSet;
import java.util.Set;

/**
 * Who the passkeys are for, as WebAuthn calls it: this installation.
 */
@Getter
@ApplicationScoped
public class RelyingParty {

    private final String id;
    private final String name;

    /**
     * Where the pages and the applications that may use the passkeys are.
     */
    private final Set<String> origins;

    @Inject
    public RelyingParty(PasskeyProperties properties, PublicAddress address, BrandProperties brand) {
        this.id = properties.relyingPartyId().orElse(address.host());
        this.name = brand.name();
        Set<String> known = new HashSet<>(properties.origins().orElse(Set.of()));
        known.add(address.origin());
        this.origins = Set.copyOf(known);
    }
}
