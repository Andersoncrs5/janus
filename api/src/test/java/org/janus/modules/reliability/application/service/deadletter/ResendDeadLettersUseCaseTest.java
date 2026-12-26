package org.janus.modules.reliability.application.service.deadletter;

import org.janus.modules.reliability.application.dto.deadletter.ResentLettersDTO;
import org.janus.modules.reliability.port.in.deadletter.IManageDeadLettersUseCase;
import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ResendDeadLettersUseCase")
class ResendDeadLettersUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();

    @Mock
    DeadLetterRepository repository;
    @Mock
    IManageDeadLettersUseCase deadLetters;
    @InjectMocks
    ResendDeadLettersUseCase useCase;

    @Test
    @DisplayName("gives the letters of a queue back one by one, so that one that cannot go does not hold the others")
    void resends() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();
        when(repository.findOldest("doors", 500)).thenReturn(List.of(first, second, third));
        when(deadLetters.resend(any(), eq(OPERATOR))).thenReturn(Result.ok());
        when(deadLetters.resend(second, OPERATOR)).thenReturn(Result.conflict("Nobody listens"));

        assertThat(useCase.execute("doors", OPERATOR)).isEqualTo(new ResentLettersDTO(2, 1));

        InOrder order = inOrder(deadLetters);
        order.verify(deadLetters).resend(first, OPERATOR);
        order.verify(deadLetters).resend(second, OPERATOR);
        order.verify(deadLetters).resend(third, OPERATOR);
    }
}
