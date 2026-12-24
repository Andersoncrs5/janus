package org.janus.modules.authentication.domain.session;

import org.janus.shared.domain.security.AssuranceLevel;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * When somebody proved who they are, and how.
 */
public record Authentication(OffsetDateTime at, Set<AuthenticationMethod> methods) {

    private static final String MULTI_FACTOR = "mfa";

    public Authentication {
        methods = Collections.unmodifiableSet(EnumSet.copyOf(methods));
    }

    public boolean isMultiFactor() {
        return AuthenticationMethod.areMultiFactor(methods);
    }

    public AssuranceLevel level() {
        return isMultiFactor() ? AssuranceLevel.TWO_FACTORS : AssuranceLevel.ONE_FACTOR;
    }

    /**
     * @return what a token says about this, with the names of OpenID Connect
     */
    public Map<String, Object> toClaims() {
        return Map.of("auth_time", at.toEpochSecond(), "amr", references(), "acr", level().getReference());
    }

    /**
     * @return the methods as the {@code amr} claim names them (RFC 8176)
     */
    public List<String> references() {
        Stream<String> names = methods.stream().map(AuthenticationMethod::getReference);
        return (isMultiFactor() ? Stream.concat(names, Stream.of(MULTI_FACTOR)) : names).toList();
    }
}
