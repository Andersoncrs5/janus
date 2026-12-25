package org.janus.modules.authentication.domain.event;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.janus.modules.authentication.domain.session.LoginOddity;
import org.janus.modules.identity.domain.event.UserEvent;
import org.janus.shared.domain.client.ClientInfo;

import java.util.Set;
import java.util.UUID;

/**
 * The user logged in, but not as always.
 *
 * @param client where they came from. Only the user gets to know it
 */
public record UnusualLogin(UUID userId, UUID sessionId, Set<LoginOddity> oddities, @JsonIgnore ClientInfo client)
        implements UserEvent {

    @Override
    public String type() {
        return "session.unusual";
    }
}
