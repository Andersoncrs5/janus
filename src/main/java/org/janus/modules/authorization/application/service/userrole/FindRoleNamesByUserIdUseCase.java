package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.port.in.userrole.IFindRoleNamesByUserIdUseCase;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.result.Result;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class FindRoleNamesByUserIdUseCase implements IFindRoleNamesByUserIdUseCase {

    private final UserRoleRepository repository;

    @Override
    public Result<List<String>> execute(UUID userId) {
        return Result.ok(repository.findRolesOnlyNameByUserId(userId));
    }
}
