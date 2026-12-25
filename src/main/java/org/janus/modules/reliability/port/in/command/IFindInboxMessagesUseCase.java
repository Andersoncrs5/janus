package org.janus.modules.reliability.port.in.command;

import org.janus.modules.reliability.application.dto.inbox.InboxFilterDTO;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IFindInboxMessagesUseCase {

    Page<InboxMessage> findAll(InboxFilterDTO filter);

    Result<InboxMessage> findById(UUID id);
}
