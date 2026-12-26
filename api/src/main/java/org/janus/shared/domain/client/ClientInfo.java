package org.janus.shared.domain.client;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Objects;

/**
 * Where a request comes from.
 *
 * @param ipAddress address of the client, {@code null} when it is not known
 * @param userAgent what the client says it is, {@code null} when it says nothing
 * @param device    what tells the device apart from others
 */
public record ClientInfo(String ipAddress, String userAgent, DeviceMark device) {

    private static final int MAX_USER_AGENT = 512;

    public ClientInfo {
        userAgent = userAgent == null || userAgent.isBlank() ? null : userAgent.strip();
        if (userAgent != null && userAgent.length() > MAX_USER_AGENT) {
            userAgent = userAgent.substring(0, MAX_USER_AGENT);
        }
        device = Objects.requireNonNullElse(device, DeviceMark.NONE);
    }

    public ClientInfo(String ipAddress, String userAgent) {
        this(ipAddress, userAgent, DeviceMark.NONE);
    }

    /**
     * Where the client is, for what counts requests by address: an IPv6 client changes its address at will,
     * but not the first half, which is the network that it was given.
     */
    public String network() {
        return networkOf(32, 64);
    }

    /**
     * @return whether both are likely to belong to the same provider, and so to the same region. The address of a home
     * or of a phone changes all the time, but not that much
     */
    public boolean isNear(ClientInfo other) {
        return networkOf(16, 32).equals(other.networkOf(16, 32));
    }

    private String networkOf(int bits, int bitsOfIpv6) {
        if (ipAddress == null) {
            return "unknown";
        }
        try {
            byte[] address = InetAddress.ofLiteral(ipAddress).getAddress();
            int kept = address.length == 4 ? bits : bitsOfIpv6;
            String network = InetAddress.getByAddress(
                    Arrays.copyOf(Arrays.copyOf(address, kept / Byte.SIZE), address.length)).getHostAddress();
            return kept == address.length * Byte.SIZE ? network : network + "/" + kept;
        } catch (IllegalArgumentException | UnknownHostException e) {
            return ipAddress;
        }
    }
}
