package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.in.user.IExistsUserByEmailUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;

@ApplicationScoped
@RequiredArgsConstructor
public class ExistsUserByEmailUseCase implements IExistsUserByEmailUseCase {

    private final UserRepository repository;

    @Override
    public Result<Boolean> execute(String email) {
        return Result.success(
                repository.existsByEmail(email)
        );
    }
}
