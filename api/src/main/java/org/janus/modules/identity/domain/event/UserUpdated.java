package org.janus.modules.identity.domain.event;

import java.util.List;
import java.util.UUID;

/**
 * The user has another name or username.
 *
 * @param fields which of them. Nobody gets the names themselves from here, because they are personal data
 */
public record UserUpdated(UUID userId, List<String> fields) implements UserEvent {

    @Override
    public String type() {
        return "user.updated";
    }
}
