package org.janus.modules.oauth.domain.event;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;

import java.util.List;
import java.util.UUID;

/**
 * @param id       who the application is for Janus
 * @param clientId who it is for the other systems
 * @param changes  what is not as it was, when the change is an update
 */
public record OAuthClientChanged(UUID id, String clientId, Change change,
                                 @JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldChange> changes)
        implements DomainEvent {

    public OAuthClientChanged(UUID id, String clientId, Change change) {
        this(id, clientId, change, List.of());
    }

    @Override
    public String type() {
        return change.of("oauth-client");
    }

    @Override
    public String subject() {
        return id.toString();
    }
}
