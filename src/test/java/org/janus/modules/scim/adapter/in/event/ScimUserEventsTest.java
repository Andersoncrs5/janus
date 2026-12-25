package org.janus.modules.scim.adapter.in.event;

import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.scim.port.in.IManageResourcesUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("What another system said about a user")
class ScimUserEventsTest {

    @Mock
    IManageResourcesUseCase resources;

    @InjectMocks
    ScimUserEvents events;

    @Test
    @DisplayName("goes away with the user")
    void forgotten() {
        UUID user = UUID.randomUUID();

        events.forget(new UserDeleted(user));

        verify(resources).forget(user);
        verifyNoMoreInteractions(resources);
    }
}
