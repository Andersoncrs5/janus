package org.janus.modules.passkey.application.service.passkey;

import jakarta.enterprise.event.Event;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.domain.event.PasskeyAdded;
import org.janus.modules.passkey.port.out.PasskeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.exception.DataIntegrityViolationException.Kind;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("NewPasskeys")
class NewPasskeysTest {

    @Mock
    PasskeyRepository repository;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    NewPasskeys passkeys;

    private final PasskeyEntity passkey =
            PasskeyEntity.builder().id(UUID.randomUUID()).userId(UUID.randomUUID()).build();

    @Test
    @DisplayName("stores the passkey and tells the others")
    void stores() {
        when(repository.insert(passkey)).thenReturn(passkey);

        assertThat(passkeys.store(passkey)).returns(201, Result::getStatus).returns(passkey, Result::getData);

        InOrder order = inOrder(repository, events);
        order.verify(repository).insert(passkey);
        order.verify(events).fire(new PasskeyAdded(passkey.getUserId(), passkey.getId()));
    }

    @Test
    @DisplayName("does not take the passkey of somebody else")
    void existing() {
        when(repository.insert(passkey)).thenThrow(violationOf(Kind.UNIQUE, "uk_passkeys_credential_id"));

        assertThat(passkeys.store(passkey))
                .returns(409, Result::getStatus)
                .returns("passkey_exists", Result::getCode);
        verifyNoInteractions(events);
    }
}
