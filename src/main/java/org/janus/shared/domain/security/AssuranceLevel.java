package org.janus.shared.domain.security;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Optional;

/**
 * How sure it is that a user is who they say, as the {@code acr} claim and the {@code acr_values} parameter name it.
 */
@Getter
@RequiredArgsConstructor
public enum AssuranceLevel {
    ONE_FACTOR("urn:janus:acr:1fa"),
    TWO_FACTORS("urn:janus:acr:2fa");

    private final String reference;

    public static Optional<AssuranceLevel> parse(String reference) {
        return Arrays.stream(values()).filter(level -> level.reference.equals(reference)).findFirst();
    }
}
