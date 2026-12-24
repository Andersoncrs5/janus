package org.janus.modules.reliability.application.service.inbox;

import org.janus.modules.reliability.port.out.InboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExistsInboxByMessageKeyAndConsumerGroupUseCaseTest {

    @Mock
    private InboxRepository repository;

    @InjectMocks
    private ExistsInboxByMessageKeyAndConsumerGroupUseCase useCase;

    private String messageKey;
    private String consumerGroup;

    @BeforeEach
    void setUp() {
        messageKey = "order-created-123";
        consumerGroup = "order-processing-group";
    }

    @Test
    @DisplayName("Should return true when inbox record exists")
    void shouldReturnTrueWhenRecordExists() {
        when(repository.existsByMessageKeyAndConsumerGroup(messageKey, consumerGroup))
                .thenReturn(true);

        boolean exists = useCase.execute(messageKey, consumerGroup);

        assertThat(exists).isTrue();
        verify(repository, times(1)).existsByMessageKeyAndConsumerGroup(messageKey, consumerGroup);
    }

    @Test
    @DisplayName("Should return false when inbox record does not exist")
    void shouldReturnFalseWhenRecordDoesNotExist() {
        when(repository.existsByMessageKeyAndConsumerGroup(messageKey, consumerGroup))
                .thenReturn(false);

        boolean exists = useCase.execute(messageKey, consumerGroup);

        assertThat(exists).isFalse();
        verify(repository, times(1)).existsByMessageKeyAndConsumerGroup(messageKey, consumerGroup);
    }
}
