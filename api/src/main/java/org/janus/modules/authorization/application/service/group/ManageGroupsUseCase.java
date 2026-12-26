package org.janus.modules.authorization.application.service.group;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.group.CreateGroupDTO;
import org.janus.modules.authorization.application.dto.group.GroupDTO;
import org.janus.modules.authorization.application.dto.group.GroupFilterDTO;
import org.janus.modules.authorization.application.dto.group.UpdateGroupDTO;
import org.janus.modules.authorization.application.mapper.GroupMapper;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.event.GroupChanged;
import org.janus.modules.authorization.port.in.group.IManageGroupsUseCase;
import org.janus.modules.authorization.port.out.GroupRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageGroupsUseCase implements IManageGroupsUseCase {

    private final GroupRepository repository;
    private final RoleRepository roles;
    private final PrivilegeGuard privilegeGuard;
    private final GroupMapper mapper;
    private final ChangeFinder changes;
    private final Event<DomainEvent> events;

    @Override
    public Page<GroupEntity> findAll(GroupFilterDTO filter) {
        return repository.findAll(filter);
    }

    @Override
    public Result<GroupEntity> find(UUID id) {
        return repository.findById(id).map(Result::ok).orElseGet(GroupConstraints::unknown);
    }

    @Override
    @ResultTransaction
    public Result<GroupEntity> create(CreateGroupDTO dto) {
        return guard(() -> Result.created(repository.insert(mapper.toEntity(dto))), GroupConstraints.ERRORS)
                .onSuccess(group -> events.fire(new GroupChanged(group.getId(), Change.CREATED)));
    }

    @Override
    @ResultTransaction
    public Result<GroupEntity> update(UUID id, UpdateGroupDTO dto, Caller operator) {
        GroupEntity group = repository.findByIdForUpdate(id).orElse(null);
        if (group == null) {
            return GroupConstraints.unknown();
        }
        GroupDTO before = mapper.toDTO(group);
        mapper.updateEntityFromDto(dto, group);
        return checkHandover(before, group, operator)
                .flatMap(allowed -> guard(() -> Result.ok(repository.save(group)), GroupConstraints.ERRORS))
                .onSuccess(saved -> tell(id, changes.between(before, mapper.toDTO(saved))));
    }

    /**
     * From then on another system gives the roles of the group to whom it wants, so the operator has to be somebody who
     * could give them to everybody.
     */
    private Result<Void> checkHandover(GroupDTO before, GroupEntity group, Caller operator) {
        return group.getIsProvisioned() && !before.getIsProvisioned()
                ? privilegeGuard.checkAssignments(roles.findByGroupId(group.getId()), operator)
                : Result.ok();
    }

    private void tell(UUID id, List<FieldChange> differences) {
        if (!differences.isEmpty()) {
            events.fire(new GroupChanged(id, Change.UPDATED, differences));
        }
    }

    @Override
    @ResultTransaction
    public Result<Void> delete(UUID id, Caller operator) {
        if (repository.findByIdForUpdate(id).isEmpty()) {
            return GroupConstraints.unknown();
        }
        return privilegeGuard.checkRevocations(roles.findByGroupId(id), operator).onSuccess(allowed -> {
            repository.deleteById(id);
            events.fire(new GroupChanged(id, Change.DELETED));
        });
    }
}
