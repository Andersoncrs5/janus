package org.janus.modules.reliability.port.in.deadletter;

import org.janus.modules.reliability.application.dto.deadletter.DeadLetterDTO;
import org.janus.modules.reliability.application.dto.deadletter.DeadLetterFilterDTO;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

public interface IManageDeadLettersUseCase {

    Page<DeadLetter> findAll(DeadLetterFilterDTO filter);

    Result<DeadLetterDTO> findById(UUID id);

    Result<Void> resend(UUID id, Caller operator);

    Result<Void> discard(UUID id);
}
