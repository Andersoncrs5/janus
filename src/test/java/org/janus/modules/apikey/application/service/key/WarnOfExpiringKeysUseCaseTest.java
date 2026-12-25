package org.janus.modules.apikey.application.service.key;

import jakarta.enterprise.event.Event;
import org.janus.modules.apikey.ApiKeySamples;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.event.ApiKeyExpiring;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.properties.ApiKeyProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("WarnOfExpiringKeysUseCase")
class WarnOfExpiringKeysUseCaseTest {

    @Mock
    ApiKeyRepository repository;
    @Mock
    Event<DomainEvent> events;
    @Spy
    ApiKeyProperties properties = ConfigMappings.of(ApiKeyProperties.class, Map.of());
    @Spy
    TestClock clock = new TestClock();
    @InjectMocks
    WarnOfExpiringKeysUseCase useCase;

    private static ApiKeyEntity key() {
        ApiKeyEntity key = ApiKeySamples.keyOf(UUID.randomUUID(), ApiKeySecret.generate(), "users:read");
        key.setId(UUID.randomUUID());
        return key;
    }

    private static ApiKeyExpiring warningAbout(ApiKeyEntity key) {
        return new ApiKeyExpiring(key.getUserId(), key.getId(), key.getStart(), key.getExpiresAt());
    }

    @Test
    @DisplayName("tells once about each key that stops working in a week")
    void warns() {
        ApiKeyEntity first = key();
        ApiKeyEntity second = key();
        when(repository.markExpiring(clock.now(), Duration.ofDays(7))).thenReturn(List.of(first, second));

        useCase.execute();

        InOrder order = inOrder(repository, events);
        order.verify(repository).markExpiring(clock.now(), Duration.ofDays(7));
        order.verify(events).fire(warningAbout(first));
        order.verify(events).fire(warningAbout(second));
        order.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("says nothing when every key has time")
    void nothing() {
        when(repository.markExpiring(clock.now(), Duration.ofDays(7))).thenReturn(List.of());

        useCase.execute();

        verifyNoInteractions(events);
    }
}
