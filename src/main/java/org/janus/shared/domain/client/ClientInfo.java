package org.janus.shared.domain.client;

/**
 * Where a request comes from.
 *
 * @param ipAddress address of the client, {@code null} when it is not known
 * @param userAgent what the client says it is, {@code null} when it says nothing
 */
public record ClientInfo(String ipAddress, String userAgent) {

    private static final int MAX_USER_AGENT = 512;

    public ClientInfo {
        userAgent = userAgent == null || userAgent.isBlank() ? null : userAgent.strip();
        if (userAgent != null && userAgent.length() > MAX_USER_AGENT) {
            userAgent = userAgent.substring(0, MAX_USER_AGENT);
        }
    }
}
