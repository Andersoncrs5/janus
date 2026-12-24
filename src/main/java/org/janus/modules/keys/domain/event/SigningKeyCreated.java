package org.janus.modules.keys.domain.event;

/**
 * There is a new key. It may not sign yet.
 */
public record SigningKeyCreated(String kid) implements SigningKeyEvent {

    @Override
    public String type() {
        return "signing-key.created";
    }
}
