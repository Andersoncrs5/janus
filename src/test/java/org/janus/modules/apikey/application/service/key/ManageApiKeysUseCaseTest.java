package org.janus.modules.apikey.application.service.key;

import jakarta.enterprise.event.Event;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.event.ApiKeyRevoked;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageApiKeysUseCase")
class ManageApiKeysUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    ApiKeyRepository repository;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ManageApiKeysUseCase useCase;

    private static ApiKeyEntity keyOf(UUID userId) {
        return ApiKeyEntity.builder().id(UUID.randomUUID()).userId(userId).build();
    }

    @Test
    @DisplayName("finds the keys of the user")
    void finds() {
        List<ApiKeyEntity> keys = List.of(keyOf(USER));
        when(repository.findByUserId(USER)).thenReturn(keys);

        assertThat(useCase.find(USER)).isEqualTo(keys);
    }

    @Test
    @DisplayName("revokes a key and tells the others")
    void revokes() {
        ApiKeyEntity key = keyOf(USER);
        when(repository.findByIdForUpdate(key.getId())).thenReturn(Optional.of(key));

        assertThat(useCase.revoke(USER, key.getId()).isSuccess()).isTrue();

        InOrder order = inOrder(repository, events);
        order.verify(repository).deleteById(key.getId());
        order.verify(events).fire(new ApiKeyRevoked(USER, key.getId()));
    }

    @Test
    @DisplayName("does not tell that somebody else has the key")
    void ofSomebodyElse() {
        ApiKeyEntity key = keyOf(UUID.randomUUID());
        when(repository.findByIdForUpdate(key.getId())).thenReturn(Optional.of(key));

        assertThat(useCase.revoke(USER, key.getId())).returns(404, Result::getStatus);
        assertThat(useCase.revoke(USER, UUID.randomUUID())).returns(404, Result::getStatus);
        verify(repository, never()).deleteById(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("revokes the keys of a user who is gone")
    void deletedUser() {
        ApiKeyEntity first = keyOf(USER);
        ApiKeyEntity second = keyOf(USER);
        when(repository.findByUserId(USER)).thenReturn(List.of(first, second));

        useCase.revokeAll(USER);

        verify(repository).deleteAllById(List.of(first.getId(), second.getId()));
        verify(events).fire(new ApiKeyRevoked(USER, first.getId()));
        verify(events).fire(new ApiKeyRevoked(USER, second.getId()));
    }
}
