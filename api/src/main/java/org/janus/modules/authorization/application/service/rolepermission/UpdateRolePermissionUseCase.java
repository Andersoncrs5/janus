package org.janus.modules.authorization.application.service.rolepermission;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.rolepermission.RolePermissionDTO;
import org.janus.modules.authorization.application.dto.rolepermission.UpdateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.RolePermissionMapper;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.event.RolePermissionChanged;
import org.janus.modules.authorization.port.in.rolepermission.IUpdateRolePermissionUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class UpdateRolePermissionUseCase implements IUpdateRolePermissionUseCase {

    private final RolePermissionRepository repository;
    private final RolePermissionMapper mapper;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final PrivilegeGuard privilegeGuard;
    private final ChangeFinder changes;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<RolePermissionEntity> execute(UpdateRolePermissionDTO dto, UUID id, Caller operator) {
        RolePermissionEntity grant = repository.findByIdForUpdate(id).orElse(null);
        if (grant == null) {
            return Result.notFound("Role Permission not found");
        }
        RoleEntity role = roleRepository.findByIdWithDeleted(grant.getRoleId()).orElseThrow();
        PermissionEntity permission = permissionRepository.findByIdWithDeleted(grant.getPermissionId()).orElseThrow();
        return privilegeGuard.checkGrant(role, permission, operator).flatMap(allowed -> {
            RolePermissionDTO before = mapper.toDTO(grant);
            mapper.updateEntityFromDto(dto, grant);
            RolePermissionEntity saved = repository.save(grant);
            List<FieldChange> differences = changes.between(before, mapper.toDTO(saved));
            if (!differences.isEmpty()) {
                events.fire(new RolePermissionChanged(
                        grant.getRoleId(), grant.getPermissionId(), Change.UPDATED, differences));
            }
            return Result.ok(saved);
        });
    }
}
