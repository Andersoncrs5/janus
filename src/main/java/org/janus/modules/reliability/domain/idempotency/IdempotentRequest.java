package org.janus.modules.reliability.domain.idempotency;

import lombok.With;

import java.util.UUID;

/**
 * @param caller      who sent it. Each caller has their own keys.
 * @param key         value that the client chose for the request
 * @param fingerprint digest of what is asked, to notice a key that is used for something else
 */
public record IdempotentRequest(String caller, UUID key, @With String fingerprint) {
}
