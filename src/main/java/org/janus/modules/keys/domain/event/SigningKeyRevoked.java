package org.janus.modules.keys.domain.event;

/**
 * The tokens that this key signed are not valid anymore.
 */
public record SigningKeyRevoked(String kid) implements SigningKeyEvent {

    @Override
    public String type() {
        return "signing-key.revoked";
    }
}
