package org.janus.modules.passkey.domain.ceremony;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The signatures that a passkey may use, the best ones first, with their numbers in COSE.
 */
@Getter
@RequiredArgsConstructor
public enum PasskeyAlgorithm {
    ED25519(-8),
    ES256(-7),
    /** For older versions of Windows Hello. */
    RS256(-257);

    private final int id;
}
