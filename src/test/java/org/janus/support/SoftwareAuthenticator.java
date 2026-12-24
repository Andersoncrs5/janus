package org.janus.support;

import com.fasterxml.jackson.dataformat.cbor.CBORFactory;
import com.fasterxml.jackson.dataformat.cbor.CBORGenerator;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECPoint;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A browser and an authenticator in one, which keeps the keys in memory. What it answers is signed for real: only the
 * screen and the finger are missing.
 */
public final class SoftwareAuthenticator {

    /**
     * The one of Google Password Manager.
     */
    public static final UUID AAGUID = UUID.fromString("ea9b8d66-4d01-1d21-3ce4-b6b48cb575d4");

    private static final int USER_PRESENT = 0x01;
    private static final int USER_VERIFIED = 0x04;
    private static final int BACKUP_ELIGIBLE = 0x08;
    private static final int BACKED_UP = 0x10;
    private static final int HAS_CREDENTIAL = 0x40;

    private final KeyPair keys = newKeys();
    private final byte[] credentialId = new byte[32];
    private final String origin;
    private int flags = USER_PRESENT | USER_VERIFIED | BACKUP_ELIGIBLE | BACKED_UP;
    private int uses;
    private boolean countsUses;
    private String userHandle;

    /**
     * @param origin where the page that asks is
     */
    public SoftwareAuthenticator(String origin) {
        this.origin = origin;
        new SecureRandom().nextBytes(credentialId);
    }

    /**
     * Stops asking for the finger, the face or the PIN.
     */
    public SoftwareAuthenticator withoutUserVerification() {
        flags &= ~USER_VERIFIED;
        return this;
    }

    /**
     * Behaves as a hardware key: it does not copy its keys anywhere, and counts how many times they were used.
     */
    public SoftwareAuthenticator hardware(int usesSoFar) {
        flags &= ~(BACKUP_ELIGIBLE | BACKED_UP);
        countsUses = true;
        uses = usesSoFar;
        return this;
    }

    public String credentialId() {
        return encode(credentialId);
    }

    /**
     * Does what {@code navigator.credentials.create()} does.
     */
    public Map<String, Object> create(Map<String, Object> options) {
        userHandle = (String) child(options, "user").get("id");
        byte[] data = authenticatorData((String) child(options, "rp").get("id"), true);
        byte[] attestation = cbor(out -> {
            out.writeStartObject();
            out.writeStringField("fmt", "none");
            out.writeObjectFieldStart("attStmt");
            out.writeEndObject();
            out.writeBinaryField("authData", data);
            out.writeEndObject();
        });
        return credential(Map.of(
                "clientDataJSON", encode(clientData("webauthn.create", options)),
                "attestationObject", encode(attestation),
                "authenticatorData", encode(data),
                "publicKeyAlgorithm", -7,
                "transports", List.of("internal", "hybrid")));
    }

    /**
     * Does what {@code navigator.credentials.get()} does.
     */
    public Map<String, Object> get(Map<String, Object> options) {
        byte[] data = authenticatorData((String) options.get("rpId"), false);
        byte[] clientData = clientData("webauthn.get", options);
        return credential(Map.of(
                "clientDataJSON", encode(clientData),
                "authenticatorData", encode(data),
                "signature", encode(sign(data, sha256(clientData))),
                "userHandle", userHandle));
    }

    private Map<String, Object> credential(Map<String, Object> response) {
        return Map.of(
                "id", credentialId(),
                "rawId", credentialId(),
                "type", "public-key",
                "authenticatorAttachment", "platform",
                "clientExtensionResults", Map.of(),
                "response", response);
    }

    private byte[] clientData(String type, Map<String, Object> options) {
        return """
                {"type":"%s","challenge":"%s","origin":"%s","crossOrigin":false}"""
                .formatted(type, options.get("challenge"), origin).getBytes(StandardCharsets.UTF_8);
    }

    private byte[] authenticatorData(String relyingPartyId, boolean isNew) {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        data.writeBytes(sha256(relyingPartyId.getBytes(StandardCharsets.UTF_8)));
        data.write(isNew ? flags | HAS_CREDENTIAL : flags);
        data.writeBytes(ByteBuffer.allocate(4).putInt(countsUses ? ++uses : 0).array());
        if (isNew) {
            data.writeBytes(ByteBuffer.allocate(18)
                    .putLong(AAGUID.getMostSignificantBits())
                    .putLong(AAGUID.getLeastSignificantBits())
                    .putShort((short) credentialId.length)
                    .array());
            data.writeBytes(credentialId);
            data.writeBytes(publicKey());
        }
        return data.toByteArray();
    }

    /**
     * @return the key as COSE writes it (RFC 9053): the type, the algorithm, the curve and the point
     */
    private byte[] publicKey() {
        ECPoint point = ((ECPublicKey) keys.getPublic()).getW();
        return cbor(out -> {
            out.writeStartObject();
            out.writeFieldId(1);
            out.writeNumber(2);
            out.writeFieldId(3);
            out.writeNumber(-7);
            out.writeFieldId(-1);
            out.writeNumber(1);
            out.writeFieldId(-2);
            out.writeBinary(coordinate(point.getAffineX()));
            out.writeFieldId(-3);
            out.writeBinary(coordinate(point.getAffineY()));
            out.writeEndObject();
        });
    }

    private static byte[] coordinate(BigInteger value) {
        byte[] bytes = value.toByteArray();
        byte[] coordinate = new byte[32];
        int length = Math.min(bytes.length, 32);
        System.arraycopy(bytes, bytes.length - length, coordinate, 32 - length, length);
        return coordinate;
    }

    private byte[] sign(byte[]... parts) {
        try {
            Signature signature = Signature.getInstance("SHA256withECDSA");
            signature.initSign(keys.getPrivate());
            for (byte[] part : parts) {
                signature.update(part);
            }
            return signature.sign();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static KeyPair newKeys() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] sha256(byte[] value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private interface Content {
        void writeTo(CBORGenerator out) throws IOException;
    }

    private static byte[] cbor(Content content) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (CBORGenerator out = new CBORFactory().createGenerator(bytes)) {
            content.writeTo(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private static String encode(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> child(Map<String, Object> options, String name) {
        return (Map<String, Object>) options.get(name);
    }
}
