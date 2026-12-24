package org.janus.shared.domain.client;

import jakarta.annotation.Nullable;

import java.math.BigInteger;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The addresses that start alike, such as {@code 203.0.113.0/24}, or a single address.
 */
public final class Network {

    private static final Pattern FORM = Pattern.compile("([0-9A-Fa-f.:]+)(?:/(\\d{1,3}))?");

    private final int addressLength;
    private final int freeBits;
    private final BigInteger start;

    private Network(int addressLength, int freeBits, BigInteger start) {
        this.addressLength = addressLength;
        this.freeBits = freeBits;
        this.start = start;
    }

    /**
     * @return nothing when the text may mean something else, as in {@code 203.0.113.7/24}: one address or 256?
     */
    public static Optional<Network> parse(String text) {
        Matcher form = FORM.matcher(text);
        if (!form.matches()) {
            return Optional.empty();
        }
        return addressOf(form.group(1))
                .filter(address -> address instanceof Inet6Address || address.getHostAddress().equals(form.group(1)))
                .map(InetAddress::getAddress)
                .flatMap(address -> {
                    int bits = address.length * Byte.SIZE;
                    int freeBits = form.group(2) == null ? 0 : bits - Integer.parseInt(form.group(2));
                    BigInteger number = new BigInteger(1, address);
                    return freeBits < 0 || !number.shiftRight(freeBits).shiftLeft(freeBits).equals(number)
                            ? Optional.empty()
                            : Optional.of(new Network(address.length, freeBits, number.shiftRight(freeBits)));
                });
    }

    /**
     * @param address of a client, {@code null} when nobody knows it
     */
    public boolean contains(@Nullable String address) {
        if (address == null) {
            return false;
        }
        int zone = address.indexOf('%');
        return addressOf(zone < 0 ? address : address.substring(0, zone))
                .map(InetAddress::getAddress)
                .filter(bytes -> bytes.length == addressLength)
                .filter(bytes -> new BigInteger(1, bytes).shiftRight(freeBits).equals(start))
                .isPresent();
    }

    private static Optional<InetAddress> addressOf(String text) {
        try {
            return Optional.of(InetAddress.ofLiteral(text));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
