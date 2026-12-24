package org.janus.modules.apikey.domain.event;

import org.janus.shared.domain.event.Refusal;

import java.util.UUID;

/**
 * Somebody who has the key did not get in with it.
 *
 * @param reason code of the answer
 */
public record ApiKeyRefused(UUID userId, UUID keyId, String reason) implements Refusal {

    @Override
    public String type() {
        return "api-key.refused";
    }

    @Override
    public String subject() {
        return userId.toString();
    }
}
