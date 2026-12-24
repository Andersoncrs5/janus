package org.janus.modules.reliability.application.service.inbox;

import org.janus.modules.reliability.application.dto.inbox.UpdateInboxDTO;
import org.janus.modules.reliability.application.mapper.InboxMapper;
import org.janus.modules.reliability.domain.entity.InboxEntity;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.enums.InboxStatusEnum;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UpdateInboxUseCase")
class UpdateInboxUseCaseTest {

    private static final UUID ID = UUID.randomUUID();
    private static final UpdateInboxDTO DTO = new UpdateInboxDTO(InboxStatusEnum.COMPLETED, null);

    @Mock
    InboxRepository repository;

    @Spy
    InboxMapper mapper = Mappers.getMapper(InboxMapper.class);

    @InjectMocks
    UpdateInboxUseCase useCase;

    @Test
    @DisplayName("locks the record, changes only what was sent and saves it")
    void changesOnlyWhatWasSent() {
        InboxEntity inbox = InboxEntity.builder()
                .id(ID).messageKey("key").status(InboxStatusEnum.PROCESSING).responseCode(202).build();
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(inbox));
        when(repository.save(inbox)).thenReturn(inbox);

        Result<InboxEntity> result = useCase.execute(ID, DTO);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData())
                .returns(InboxStatusEnum.COMPLETED, InboxEntity::getStatus)
                .returns(202, InboxEntity::getResponseCode)
                .returns("key", InboxEntity::getMessageKey);
        InOrder order = inOrder(repository);
        order.verify(repository).findByIdForUpdate(ID);
        order.verify(repository).save(inbox);
    }

    @Test
    @DisplayName("is not found when there is no such record")
    void unknownRecord() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());

        assertThat(useCase.execute(ID, DTO).getStatus()).isEqualTo(404);
        verify(repository, never()).save(any());
    }
}
