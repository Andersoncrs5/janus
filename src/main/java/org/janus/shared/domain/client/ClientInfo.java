package org.janus.shared.domain.client;

/**
 * Where a request comes from.
 */
public record ClientInfo(String ipAddress, String userAgent) {
}
