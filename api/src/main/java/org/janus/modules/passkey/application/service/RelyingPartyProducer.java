package org.janus.modules.passkey.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import org.janus.modules.passkey.domain.ceremony.RelyingParty;
import org.janus.shared.infrastructure.properties.BrandProperties;
import org.janus.shared.infrastructure.properties.PasskeyProperties;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.util.HashSet;
import java.util.Set;

/**
 * Makes the relying party out of the settings.
 */
@ApplicationScoped
public class RelyingPartyProducer {

    @Produces
    @Singleton
    public RelyingParty relyingParty(PasskeyProperties properties, PublicAddress address, BrandProperties brand) {
        Set<String> origins = new HashSet<>(properties.origins().orElse(Set.of()));
        origins.add(address.origin());
        return new RelyingParty(properties.relyingPartyId().orElse(address.host()), brand.name(), Set.copyOf(origins));
    }
}
