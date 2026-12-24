package org.janus.modules.reliability.domain.idempotency;

/**
 * What is stored about a request.
 *
 * @param response encrypted answer, or null while the request is running
 */
public record IdempotencyRecord(String fingerprint, String response) {
}
