package org.janus.modules.reliability.application.service.deadletter;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.application.dto.deadletter.ResentLettersDTO;
import org.janus.modules.reliability.port.in.deadletter.IManageDeadLettersUseCase;
import org.janus.modules.reliability.port.in.deadletter.IResendDeadLettersUseCase;
import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.security.Caller;

import java.util.List;
import java.util.UUID;

/**
 * Not a transaction: each letter has its own, so that what cannot go does not hold the others.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ResendDeadLettersUseCase implements IResendDeadLettersUseCase {

    private static final int AT_A_TIME = 500;

    private final DeadLetterRepository repository;
    private final IManageDeadLettersUseCase deadLetters;

    @Override
    public ResentLettersDTO execute(String queue, Caller operator) {
        List<UUID> letters = repository.findOldest(queue, AT_A_TIME);
        int resent = 0;
        for (UUID letter : letters) {
            if (deadLetters.resend(letter, operator).isSuccess()) {
                resent++;
            }
        }
        return new ResentLettersDTO(resent, letters.size() - resent);
    }
}
