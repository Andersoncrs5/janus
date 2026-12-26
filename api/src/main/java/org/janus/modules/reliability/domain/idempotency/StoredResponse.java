package org.janus.modules.reliability.domain.idempotency;

/**
 * The answer that the repetitions of a request receive.
 */
public record StoredResponse(int status, String contentType, String body) {
}
