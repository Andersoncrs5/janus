package org.janus.shared.domain.client;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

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

    /**
     * Where the client is, for what counts requests by address: an IPv6 client changes its address at will,
     * but not the first half, which is the network that it was given.
     */
    public String network() {
        if (ipAddress == null) {
            return "unknown";
        }
        try {
            InetAddress address = InetAddress.ofLiteral(ipAddress);
            if (address instanceof Inet6Address) {
                byte[] network = Arrays.copyOf(Arrays.copyOf(address.getAddress(), 8), 16);
                return InetAddress.getByAddress(network).getHostAddress() + "/64";
            }
            return address.getHostAddress();
        } catch (IllegalArgumentException | UnknownHostException e) {
            return ipAddress;
        }
    }
}
