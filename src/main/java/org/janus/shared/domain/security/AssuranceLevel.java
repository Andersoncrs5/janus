package org.janus.shared.domain.security;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * How sure it is that a user is who they say, as the {@code acr} claim and the {@code acr_values} parameter name it.
 */
@Getter
@RequiredArgsConstructor
public enum AssuranceLevel {
    ONE_FACTOR("urn:janus:acr:1fa"),
    TWO_FACTORS("urn:janus:acr:2fa");

    private final String reference;
}
