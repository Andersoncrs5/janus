package org.janus.modules.bootstrap.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.port.in.key.IManageSigningKeysUseCase;

@ApplicationScoped
@RequiredArgsConstructor
public class SigningKeysBootstrap implements BootstrapStep {

    private final IManageSigningKeysUseCase manageSigningKeys;

    @Override
    public void execute() {
        manageSigningKeys.ensure();
    }
}
