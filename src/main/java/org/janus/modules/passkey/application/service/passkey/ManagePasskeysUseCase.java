package org.janus.modules.passkey.application.service.passkey;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.passkey.application.dto.passkey.PasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.UserPasskeysDTO;
import org.janus.modules.passkey.domain.ceremony.UserHandle;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;
import org.janus.modules.passkey.port.out.PasskeyRepository;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManagePasskeysUseCase implements IManagePasskeysUseCase {

    private final PasskeyRepository repository;
    private final RelyingParty relyingParty;

    @Override
    public UserPasskeysDTO find(UUID userId) {
        return new UserPasskeysDTO(
                relyingParty.getId(),
                UserHandle.of(userId),
                repository.findByUserId(userId).stream().map(PasskeyDTO::of).toList());
    }
}
