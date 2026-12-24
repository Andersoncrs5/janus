package org.janus.modules.reliability.application.service.inbox;

import org.janus.modules.reliability.domain.entity.InboxEntity;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.enums.InboxStatusEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FindInboxByMessageKeyAndConsumerGroupUseCaseTest {

    @Mock
    private InboxRepository repository;

    @InjectMocks
    private FindInboxByMessageKeyAndConsumerGroupUseCase useCase;

    private String messageKey;
    private String consumerGroup;
    private InboxEntity entity;

    @BeforeEach
    void setUp() {
        messageKey = "order-created-123";
        consumerGroup = "order-processing-group";

        entity = new InboxEntity();
        entity.setId(UUID.randomUUID());
        entity.setMessageKey(messageKey);
        entity.setConsumerGroup(consumerGroup);
        entity.setStatus(InboxStatusEnum.PROCESSING);
        entity.setResponseCode(200);
        entity.setResponsePayload("{\"status\":\"ok\"}");
    }

    @Test
    @DisplayName("Should return Optional with InboxEntity when record exists")
    void shouldReturnInboxEntityWhenRecordExists() {
        when(repository.findByMessageKeyAndConsumerGroup(messageKey, consumerGroup))
                .thenReturn(Optional.of(entity));

        Optional<InboxEntity> result = useCase.execute(messageKey, consumerGroup);

        assertThat(result.isPresent()).isTrue();
        assertThat(result.get().getId()).isEqualTo(entity.getId());
        assertThat(result.get().getMessageKey()).isEqualTo(messageKey);
        assertThat(result.get().getConsumerGroup()).isEqualTo(consumerGroup);

        verify(repository, times(1)).findByMessageKeyAndConsumerGroup(messageKey, consumerGroup);
    }

    @Test
    @DisplayName("Should return empty Optional when record does not exist")
    void shouldReturnEmptyOptionalWhenRecordDoesNotExist() {
        when(repository.findByMessageKeyAndConsumerGroup(messageKey, consumerGroup))
                .thenReturn(Optional.empty());

        Optional<InboxEntity> result = useCase.execute(messageKey, consumerGroup);

        assertThat(result.isEmpty()).isTrue();
        verify(repository, times(1)).findByMessageKeyAndConsumerGroup(messageKey, consumerGroup);
    }

}
